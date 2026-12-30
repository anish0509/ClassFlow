package com.anish18.classflow.core.ai

import android.graphics.Bitmap
import android.util.Base64
import android.util.Log
import org.json.JSONArray
import org.json.JSONObject
import com.anish18.classflow.core.data.model.AttendanceStatus
import com.anish18.classflow.core.data.repository.AppSettings
import java.io.ByteArrayOutputStream
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.withTimeout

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
                val contents = JSONArray().put(
                    JSONObject()
                        .put("role", "user")
                        .put("parts", JSONArray().put(JSONObject().put("text", "Reply with only the single word: Connected")))
                )
                GeminiRestClient.generateContent(
                    apiKey = trimmedKey,
                    modelName = resolvedModel,
                    contents = contents,
                    readTimeoutMs = 15_000
                ).text?.trim().orEmpty()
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

    private fun sanitizeContextText(raw: String?): String =
        raw.orEmpty()
            .replace(Regex("""[\r\n\t]+"""), " ")
            .replace(Regex("""\p{Cntrl}"""), "")
            .trim()
            .take(180)

    suspend fun process(
        userText: String,
        history: List<ChatMessage>,
        imageBitmap: Bitmap? = null,
        extraImages: List<Bitmap> = emptyList(),
        documentName: String? = null,
        apiKeyOverride: String? = null
    ): AssistantResponse {
        val apiKey = (apiKeyOverride ?: appSettings.geminiApiKey.value)?.trim()
            ?: throw IllegalStateException("Gemini API key is not configured.")

        val rawModel = appSettings.geminiModel.value.ifBlank { "gemini-2.5-flash" }
        val modelName = if (rawModel.contains("1.5") || rawModel.contains("2.0")) "gemini-2.5-flash" else rawModel

        // ── 1. Live Academic Grounding ─────────────────────────────────────────
        val today = LocalDate.now()
        val dayOfWeek = today.dayOfWeek.name.lowercase().replaceFirstChar { it.uppercase() }
        val currentTimeStr = LocalTime.now().format(DateTimeFormatter.ofPattern("hh:mm a"))

        val allSemesters = executor.getAllSemesters()
        val activeSemesterName = allSemesters.firstOrNull { it.isActive }?.name ?: "None"
        val semestersSummary = if (allSemesters.isEmpty()) {
            "(No semesters yet)"
        } else {
            allSemesters.joinToString("\n") { s ->
                "• ${sanitizeContextText(s.name)} (${s.startDate} to ${s.endDate})${if (s.isActive) " [ACTIVE]" else ""}"
            }
        }

        val activeCourses = executor.getActiveCourses()
        val coursesSummary = activeCourses.joinToString("\n") { c ->
            "• ${sanitizeContextText(c.name)} (Code: ${sanitizeContextText(c.shortName)}, Prof: ${sanitizeContextText(c.professor)}, Default Room: ${sanitizeContextText(c.room)}, Target Attendance: ${c.minAttendanceRequirement ?: 75}%)"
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
                "• ${e.startTime}–${e.endTime}: ${sanitizeContextText(e.courseName)} (${sanitizeContextText(e.room).ifBlank { "No room" }}) $status"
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
                "• \"${sanitizeContextText(t.title)}\"${t.courseName?.let { " for ${sanitizeContextText(it)}" } ?: ""} due ${t.dueDate ?: "No due date"} [${t.priority} priority]"
            }
        }

        val examsCard = executor.getUpcomingExams(5)
        val examsSummary = if (examsCard.exams.isEmpty()) {
            "No upcoming exams scheduled."
        } else {
            examsCard.exams.joinToString("\n") { ex ->
                "• ${sanitizeContextText(ex.title)} (${sanitizeContextText(ex.courseName).ifBlank { "General" }}) on ${ex.examDate} at ${ex.examTime ?: "TBA"} in ${sanitizeContextText(ex.location).ifBlank { "TBA" }}"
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
                "• ${sanitizeContextText(r.courseName)}: ${r.percentage.toInt()}% (${r.attended}/${r.total} classes) — $statusHint"
            }
        }

        val weeklyScheduleSummary = executor.getWeeklyScheduleSummary()
            .lines()
            .joinToString("\n") { sanitizeContextText(it) }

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
            |• Active Semester: ${sanitizeContextText(activeSemesterName)}
            |
            |All Semesters:
            |$semestersSummary
            |
            |Enrolled Courses (in active semester):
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
            |• Today Tab: Live next-class countdown, daily schedule with 1-tap attendance punch menu, deadlines & exams.
            |• Week Tab: 7-day, 3-day, 1-day & Month calendar views with color-coded blocks and '+ Add' menu.
            |• Classes Tab: Enrolled subjects with animated attendance rings, per-course Goal menu (60%–100%), attachments, notes & Syllabus Checklist.
            |• Settings Tab: Academic Holidays, Notifications (1-tap notification attendance actions & live class countdown), Auto-Backup (.cf1), Widgets & Gemini setup.
            |• Bunk Advisor: Calculates safe skips: floor((attended - target% * total) / target%), or classes needed to recover: ceil((target% * total - attended) / (1 - target%)).
            |• 1-Tap Undo Stack: Reverts accidental deletions, batch imports, cancellations, reschedules, swaps, holidays & tasks via 'revert back' or confirmation Undo button.
            |
            |CORE BEHAVIORS & NLP GUIDELINES:
            |1. CONTEXT-AWARE STUDY PLANS, READINESS & WORKLOAD AUDITS:
            |   • When the student asks to plan study, revision, or exam prep: DO NOT call `addClass`. First call `getExamReadiness` / `generateRevisionPlan` if syllabus topics exist, or build an actionable plan using their ACTUAL free windows ($freeSlotsSummary).
            |   • When asked "Am I ready for exams?" / "Check syllabus progress" -> call `getExamReadiness` or `getSyllabusStatus`.
            |   • When asked "Analyze my week" / "Any clashes?" / "Busiest day?" -> call `getWeeklyWorkload`.
            |   • If asked "Can I bunk AI today?" -> use Attendance & Bunk Safety numbers directly or `simulateAttendance` for hypothetical scenarios.
            |
            |2. ACTIONS & MUTATIONS (Call tools ONLY when explicitly scheduling, modifying, or recording):
            |   • NATURAL LANGUAGE & STUDENT SHORTHAND UNDERSTANDING:
            |     Understand casual student English, abbreviations, typos, and multi-step requests fluently:
            |     - "sem 7" / "7th sem" / "sem-7" -> "Semester 7"
            |     - "tt" / "sched" -> timetable/schedule; "slots" / "lecs" / "tuts" -> class sessions
            |     - "tmrw" / "tom" -> tomorrow; "hw" / "assgn" -> assignment/task; "att" / "attendence" -> attendance
            |     - When a student asks a multi-step request (e.g. "create new sem 7 and add these courses and slots"), satisfy ALL parts of the request — never drop the semester part!
            |   • SEMESTER MANAGEMENT:
            |     - "show semesters" / "which semester am I in?" -> `listSemesters()`.
            |     - "switch to sem 5" / "open semester 6" -> `switchSemester(name="Semester 5")`.
            |     - "create new sem 7" (no timetable import) -> `createSemester(name="Semester 7", makeActive=true)`.
            |     - "delete sem 5" -> `deleteSemester(name="Semester 5")` (confirmation-gated).
            |   • TIMETABLE PHOTO / PDF & MULTI-CLASS IMPORT:
            |     If the student attaches a timetable image/PDF or lists 2+ classes to add at once, extract ALL sessions cleanly into `batchImportTimetable(entriesJson=...)` in a SINGLE call rather than adding one by one!
            |     CRITICAL: If the student mentions a NEW or SPECIFIC semester (e.g. "create new sem 7 and add these courses and slots"), ALWAYS pass `targetSemesterName="Semester 7"`, `createSemesterIfMissing=true`, and `activateSemester=true` on `batchImportTimetable` so Semester 7 is created and targeted atomically in one confirmation card!
            |   • STRICT TRUTHFULNESS RULE (NO HALLUCINATED ACTIONS):
            |     NEVER claim you created/switched a semester, scheduled a class, or imported slots unless the tool/parameter was actually called AND the tool response JSON confirms it! Always reflect the exact `targetSemester`, `willCreateSemester`, `addedCount`, and `skippedCount` returned by tools.
            |   • ADDING A SINGLE CLASS & REPEAT MODE CONFIRMATION:
            |     When adding one class (e.g. "add class AI on Wednesday 10 to 11"), check if they specified repeat frequency:
            |     - If NOT specified, ask briefly before adding:
            |       "Would you like this class to repeat **every week (weekly)**, or is it **only once (one-time)** for this date?"
            |     - When the student replies or already specified weekly/one-time, call `addClass` immediately.
            |     - Always pass 24-hour HH:mm format (e.g. "10:00", "15:00").
            |
            |   • DELETING OR CANCELLING CLASSES:
            |     - "delete only today ai class" / "cancel today's AI class" -> `deleteClasses(courseName="AI", scope="today")`.
            |     - "delete all classes of ai after today" -> `deleteClasses(courseName="AI", scope="after_today")`.
            |     - "delete all classes of ai" -> `deleteClasses(courseName="AI", scope="all")`.
            |     - "delete AI class on Wednesday" -> `deleteClasses(courseName="AI", scope="date", dateStr="...")`.
            |
            |   • REVERTING & UNDOING LAST ACTION:
            |     - Call `revertLastAction()` whenever asked to undo/revert/restore.
            |
            |   • RESCHEDULING / MOVING CLASSES:
            |     - Call `rescheduleClass(...)` with `scope="only_today"` or `"all_future"`.
            |
            |   • TASKS, EXAMS & SYLLABUS CHECKLIST:
            |     - Call `addTask`, `markTaskDone`, `addExam` as requested.
            |     - Call `toggleSyllabusTopic` when the student asks to check off or reopen a syllabus topic.
            |     - If the student attaches a syllabus image/PDF or pasted outline, call `saveSyllabusTopics`, and if they also want a study schedule, call `generateRevisionPlan`!
            |
            |   • ATTENDANCE & ADVANCED TIMETABLE ACTIONS:
            |     - Call `markAttendance` ("present", "absent", or "cancelled"), `simulateAttendance`, `reportClassCancelled`, `swapClasses`, and `declareHolidayRange`.
            |     - Notice you can chain multiple tool calls across turns when needed (e.g., `saveSyllabusTopics` then `generateRevisionPlan`).
            |
            |3. INTERACTIVE WIDGET CARDS (CRITICAL FOR UX):
            |   • ALWAYS call the matching query tool (`getTodaySchedule`, `getScheduleForDate`, `getNextClass`, `getFreeTime`, `getAttendanceSummary`, `getLowAttendance`, `getStats`, `getUpcomingTasks`, `getUpcomingExams`, `getExamReadiness`, `getWeeklyWorkload`, `getSyllabusStatus`) whenever the student asks for their schedule, daily briefing, attendance, tasks, exams, syllabus, or weekly workload—because calling those tools renders rich interactive UI widget cards (with 1-tap Present/Absent, Undo, and Task Done buttons)!
            |   • When a query tool returns data for a card, write a crisp 1–2 sentence summary instead of repeating every row as long text bullets.
            |   • For "Daily briefing": call `getTodaySchedule` and `getStats` together, then summarize highlights concisely!
            |
            |4. TONE & RESPONSE CONSTRAINTS:
            |   • Speak in a modern, friendly, concise, and motivating student tone.
            |   • Use markdown formatting nicely (bolding, lists, emojis).
            |   • NEVER output raw JSON, internal function names, or code blocks to the student unless they explicitly ask for code.
        """.trimMargin()

        // ── 2. Build Bounded Multi-Turn History with Strict Role Alternation ──
        val contents = JSONArray()
        val pastMessages = history.filter { it.text.isNotBlank() }
            .let { list ->
                if (list.isNotEmpty() && list.last().role == ChatMessage.Role.USER && list.last().text.trim() == userText.trim()) {
                    list.dropLast(1)
                } else list
            }
            .takeLast(20)

        val firstUserIndex = pastMessages.indexOfFirst { it.role == ChatMessage.Role.USER }
        if (firstUserIndex >= 0) {
            var lastRole: String? = null
            val buffer = StringBuilder()
            fun flushBufferedTurn() {
                val r = lastRole ?: return
                val text = buffer.toString().trim()
                if (text.isNotEmpty()) {
                    contents.put(
                        JSONObject()
                            .put("role", r)
                            .put("parts", JSONArray().put(JSONObject().put("text", text)))
                    )
                }
                buffer.setLength(0)
            }
            for (i in firstUserIndex until pastMessages.size) {
                val msg = pastMessages[i]
                val role = if (msg.role == ChatMessage.Role.USER) "user" else "model"
                val cardSummary = if (msg.role == ChatMessage.Role.ASSISTANT) summarizeCardForHistory(msg.actionCard) else null
                val enrichedText = if (!cardSummary.isNullOrBlank()) "${msg.text}\n$cardSummary" else msg.text
                if (role == lastRole) {
                    if (buffer.isNotEmpty()) buffer.append("\n")
                    buffer.append(enrichedText)
                } else {
                    flushBufferedTurn()
                    lastRole = role
                    buffer.append(enrichedText)
                }
            }
            flushBufferedTurn()
            if (contents.length() > 0 && contents.optJSONObject(contents.length() - 1)?.optString("role") == "user") {
                contents.remove(contents.length() - 1)
            }
        }

        // ── 3. Send User Message & Handle Multi-Step / Batched Function Calling
        val allBitmaps = buildList {
            if (imageBitmap != null) add(imageBitmap)
            addAll(extraImages.take(5))
        }
        val userParts = JSONArray()
        if (allBitmaps.isNotEmpty()) {
            allBitmaps.forEach { bmp ->
                val baos = ByteArrayOutputStream()
                bmp.compress(Bitmap.CompressFormat.JPEG, 82, baos)
                val b64 = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
                userParts.put(
                    JSONObject().put(
                        "inlineData",
                        JSONObject()
                            .put("mimeType", "image/jpeg")
                            .put("data", b64)
                    )
                )
            }
            val defaultPrompt = if (!documentName.isNullOrBlank()) {
                "Analyze this syllabus/schedule document ($documentName). Extract syllabus units & topics or classes and save them for the relevant course."
            } else {
                "Here is an image of my timetable or syllabus. Please analyze and help extract or schedule it."
            }
            userParts.put(JSONObject().put("text", userText.ifBlank { defaultPrompt }))
        } else {
            userParts.put(JSONObject().put("text", userText))
        }
        contents.put(
            JSONObject()
                .put("role", "user")
                .put("parts", userParts)
        )

        var activeResponse = withTimeout(45_000L) {
            GeminiRestClient.generateContent(
                apiKey = apiKey,
                modelName = modelName,
                contents = contents,
                systemInstruction = systemInstruction,
                functionDeclarations = GeminiTools.functionDeclarationsJson
            )
        }

        var primaryCard: ActionCard? = null
        var lastToolName: String? = null
        var turnCreatedSemesterName: String? = null
        val fallbackLines = mutableListOf<String>()

        for (step in 0 until 5) {
            val functionCalls = activeResponse.functionCalls
            if (functionCalls.isEmpty()) break

            activeResponse.modelContent?.let { modelMsg ->
                contents.put(modelMsg)
            }

            val responseParts = JSONArray()
            for (call in functionCalls) {
                if (call.name == "createSemester") {
                    call.args["name"]?.trim()?.takeIf { it.isNotBlank() }?.let { turnCreatedSemesterName = it }
                }
                val toolExec = executeTool(
                    name = call.name,
                    args = call.args,
                    dayOfWeek = dayOfWeek,
                    activeSemesterFallback = activeSemesterName,
                    turnTargetSemesterHint = turnCreatedSemesterName
                )
                lastToolName = call.name
                val card = toolExec.card
                if (card != null) {
                    // Avoid letting StatsCard overwrite a richer domain card (e.g. Daily Briefing = schedule + stats)
                    if (primaryCard == null || card !is ActionCard.StatsCard || primaryCard is ActionCard.StatsCard) {
                        primaryCard = card
                    }
                }
                fallbackLines += toolExec.fallbackText
                responseParts.put(
                    JSONObject().put(
                        "functionResponse",
                        JSONObject()
                            .put("name", call.name)
                            .put("response", toolExec.resultJson)
                    )
                )
            }

            contents.put(
                JSONObject()
                    .put("role", "user")
                    .put("parts", responseParts)
            )

            val nextTurn = try {
                withTimeout(45_000L) {
                    GeminiRestClient.generateContent(
                        apiKey = apiKey,
                        modelName = modelName,
                        contents = contents,
                        systemInstruction = systemInstruction,
                        functionDeclarations = GeminiTools.functionDeclarationsJson
                    )
                }
            } catch (e: Exception) {
                Log.w("GeminiAssistantClient", "Tool response synthesis fallback used: ${e.message}")
                null
            }

            if (nextTurn == null) {
                return AssistantResponse(
                    text = fallbackLines.distinct().joinToString("\n"),
                    card = primaryCard,
                    suggestions = getSuggestionsFor(lastToolName.orEmpty())
                )
            }
            activeResponse = nextTurn
        }

        if (lastToolName != null) {
            val synthesized = activeResponse.text?.trim()
                ?.takeIf { it.isNotBlank() }
                ?: fallbackLines.distinct().joinToString("\n")
            return AssistantResponse(
                text = synthesized,
                card = primaryCard,
                suggestions = getSuggestionsFor(lastToolName)
            )
        }

        val replyText = activeResponse.text?.trim()
            ?: "I'm ready to help with your classes, schedule, attendance, or tasks!"

        return AssistantResponse(
            text = replyText,
            card = null,
            suggestions = executor.getProactiveSuggestions(hasGemini = true)
        )
    }

    private fun parseBoolArg(raw: String?, default: Boolean): Boolean {
        return when (raw?.trim()?.lowercase()) {
            "true", "1", "yes" -> true
            "false", "0", "no" -> false
            else -> default
        }
    }

    private fun summarizeCardForHistory(card: ActionCard?): String? = when (card) {
        is ActionCard.PendingConfirmationCard ->
            "[Card: ${card.title} | ${card.detail} | Status: ${if (card.resolved) (card.resolution ?: "Resolved") else "Pending confirmation"}]"
        is ActionCard.ConfirmationCard ->
            "[Card Result: ${card.action} — ${card.detail}]"
        is ActionCard.ErrorCard ->
            "[Card Error: ${card.reason}]"
        else -> null
    }

    private suspend fun executeTool(
        name: String,
        args: Map<String, String?>,
        dayOfWeek: String,
        activeSemesterFallback: String = "active semester",
        turnTargetSemesterHint: String? = null
    ): ToolExecutionResult {
        return when (name) {
            "addClass" -> {
                val course = args["courseName"]
                val day = args["dayOfWeek"]
                val start = args["startTime"]
                val end = args["endTime"]
                val room = args["room"]
                val repeat = args["repeatMode"] ?: "weekly"
                val semesterName = args["semesterName"]?.trim()?.takeIf { it.isNotBlank() } ?: turnTargetSemesterHint
                val card = executor.addClass(course, day, start, end, room, repeat, semesterName)
                val ok = card.icon != "⚠️"
                val json = JSONObject().apply {
                    put("status", if (ok) "success" else "error")
                    put("action", card.action)
                    put("detail", card.detail)
                    put("semester", semesterName ?: activeSemesterFallback)
                    put("course", course ?: "")
                    put("day", day ?: "")
                    put("start", start ?: "")
                    put("end", end ?: "")
                    put("room", room ?: "")
                }
                ToolExecutionResult(card, json, card.detail)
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

            "getUpcomingTasks" -> {
                val card = executor.getUpcomingTasks(10)
                val arr = JSONArray()
                card.tasks.forEach { t ->
                    arr.put(JSONObject().apply {
                        put("title", t.title)
                        put("dueDate", t.dueDate ?: "")
                        put("priority", t.priority)
                        put("course", t.courseName ?: "")
                        put("overdue", t.isOverdue)
                    })
                }
                val json = JSONObject().apply { put("tasks", arr) }
                val fallback = if (card.tasks.isEmpty()) "No pending tasks! You're caught up." else "You have ${card.tasks.size} pending task(s):"
                ToolExecutionResult(card, json, fallback)
            }

            "getUpcomingExams" -> {
                val card = executor.getUpcomingExams(10)
                val arr = JSONArray()
                card.exams.forEach { e ->
                    arr.put(JSONObject().apply {
                        put("title", e.title)
                        put("examType", e.examType)
                        put("examDate", e.examDate)
                        put("daysUntil", e.daysUntil)
                        put("course", e.courseName ?: "")
                    })
                }
                val json = JSONObject().apply { put("exams", arr) }
                val fallback = if (card.exams.isEmpty()) "No upcoming exams scheduled." else "You have ${card.exams.size} upcoming exam(s):"
                ToolExecutionResult(card, json, fallback)
            }

            "addTask" -> {
                val title = args["title"] ?: "New Task"
                val course = args["courseName"]
                val due = args["dueDate"]
                val priority = args["priority"] ?: "medium"
                val card = executor.addTask(title, course, due, priority)
                val ok = card.icon != "⚠️"
                val json = JSONObject().apply {
                    put("status", if (ok) "success" else "error")
                    put("title", title)
                    put("course", course ?: "")
                    put("dueDate", due ?: "")
                    put("detail", card.detail)
                }
                ToolExecutionResult(card, json, card.detail)
            }

            "markTaskDone" -> {
                val hint = args["titleHint"] ?: ""
                val card = executor.markTaskDone(hint)
                val ok = card.icon != "ℹ️" && card.icon != "⚠️"
                val json = JSONObject().apply {
                    put("status", if (ok) "success" else "not_found")
                    put("taskHint", hint)
                    put("detail", card.detail)
                }
                ToolExecutionResult(card, json, card.detail)
            }

            "markAttendance" -> {
                val course = args["courseName"]
                val status = AttendanceStatus.fromValue(args["status"])?.value ?: AttendanceStatus.PRESENT.value
                val date = args["date"] ?: LocalDate.now().toString()
                val card = executor.markAttendance(course, status, date)
                val ok = card.icon != "⚠️" && !card.action.contains("Not Found", ignoreCase = true)
                val json = JSONObject().apply {
                    put("result", if (ok) "success" else "error")
                    put("course", course ?: "")
                    put("attendanceStatus", status)
                    put("detail", card.detail)
                }
                ToolExecutionResult(card, json, card.detail)
            }

            "addExam" -> {
                val title = args["title"] ?: "Exam"
                val course = args["courseName"]
                val date = args["examDate"]
                val time = args["examTime"]
                val type = args["examType"] ?: "Midterm"
                val loc = args["location"]
                val card = executor.addExam(title, course, date, time, type, loc)
                val ok = card.icon != "⚠️"
                val json = JSONObject().apply {
                    put("status", if (ok) "success" else "error")
                    put("title", title)
                    put("course", course ?: "")
                    put("examDate", date ?: "")
                    put("detail", card.detail)
                }
                ToolExecutionResult(card, json, card.detail)
            }

            "deleteClasses" -> {
                val course = args["courseName"]?.trim().orEmpty()
                if (course.isEmpty()) {
                    val errCard = ActionCard.ConfirmationCard("Missing Course", "Please specify which course's classes to delete.", "⚠️", status = ConfirmationStatus.WARNING)
                    return ToolExecutionResult(errCard, JSONObject().put("status", "error").put("detail", errCard.detail), errCard.detail)
                }
                val scope = args["scope"] ?: "today"
                val dateStr = args["dateStr"]
                val detail = "Course: $course • Scope: $scope${dateStr?.let { " • Date: $it" } ?: ""}"
                val card = executor.stageConfirmation(
                    kind = PendingActionKind.DELETE_CLASSES,
                    title = "Confirm Class Deletion",
                    detail = detail,
                    warning = "Review carefully before deleting scheduled classes.",
                    confirmLabel = "Delete",
                    isDestructive = true
                ) {
                    executor.deleteClasses(courseHint = course, scope = scope, dateHint = dateStr)
                }
                val json = JSONObject().apply {
                    put("status", "awaiting_confirmation")
                    put("course", course)
                    put("scope", scope)
                    put("detail", "Please ask the user to tap Confirm or Cancel on the confirmation card.")
                }
                ToolExecutionResult(card, json, "Please confirm deleting classes for **$course** ($scope) using the card below.")
            }

            "revertLastAction" -> {
                val card = executor.revertLastAction()
                val ok = card.icon != "ℹ️" && card.icon != "⚠️"
                val json = JSONObject().apply {
                    put("status", if (ok) "success" else "noop")
                    put("detail", card.detail)
                }
                ToolExecutionResult(card, json, card.detail)
            }

            "rescheduleClass" -> {
                val course = args["courseName"] ?: "Class"
                val targetDateOrDay = args["targetDateOrDay"] ?: "today"
                val newStartTime = args["newStartTime"]
                val newEndTime = args["newEndTime"]
                val newRoom = args["newRoom"]
                val scope = args["scope"] ?: "only_today"
                val card = executor.rescheduleClass(course, targetDateOrDay, newStartTime, newEndTime, newRoom, scope)
                val ok = card.icon != "⚠️" && card.icon != "ℹ️"
                val json = JSONObject().apply {
                    put("status", if (ok) "success" else "error")
                    put("course", course)
                    put("newStartTime", newStartTime ?: "")
                    put("detail", card.detail)
                }
                ToolExecutionResult(card, json, card.detail)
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
                val card = executor.stageConfirmation(
                    kind = PendingActionKind.DECLARE_HOLIDAY_RANGE,
                    title = "Confirm Holiday Range",
                    detail = "$reason • $start to $end (max 60 days)",
                    warning = "Classes during academic holidays are suppressed in schedules and reminders (attendance history is preserved).",
                    confirmLabel = "Declare Holiday",
                    isDestructive = false
                ) {
                    executor.declareHolidayRange(start, end, reason)
                }
                val json = JSONObject().apply {
                    put("status", "awaiting_confirmation")
                    put("reason", reason)
                    put("startDate", start)
                    put("endDate", end)
                    put("detail", "Please ask the user to tap Declare Holiday or Cancel on the card.")
                }
                ToolExecutionResult(card, json, "Please confirm declaring **$reason** ($start to $end) on the card below.")
            }

            "saveSyllabusTopics" -> {
                val course = args["courseName"]?.trim().orEmpty()
                val topicsJson = args["topicsJson"] ?: "[]"
                val examTitle = args["examTitle"]
                val countHint = runCatching { JSONArray(topicsJson).length() }.getOrDefault(0)
                val card = executor.stageConfirmation(
                    kind = PendingActionKind.SAVE_SYLLABUS_TOPICS,
                    title = "Confirm Syllabus Import",
                    detail = "Course: ${course.ifBlank { "Unspecified" }} • $countHint topic(s)${examTitle?.let { " • Linked to $it" } ?: ""}",
                    confirmLabel = "Save Topics",
                    isDestructive = false
                ) {
                    executor.saveSyllabusTopics(course, topicsJson, examTitle)
                }
                val json = JSONObject().apply {
                    put("status", "awaiting_confirmation")
                    put("course", course)
                    put("count", countHint)
                }
                ToolExecutionResult(card, json, "Please review and tap **Save Topics** to add these syllabus entries.")
            }

            "generateRevisionPlan" -> {
                val course = args["courseName"] ?: ""
                val examTitle = args["examTitle"]
                val card = executor.generateRevisionPlan(course, examTitle)
                val ok = card.icon != "⚠️"
                val json = JSONObject().apply {
                    put("status", if (ok) "success" else "error")
                    put("action", card.action)
                    put("detail", card.detail)
                }
                ToolExecutionResult(card, json, "${card.action}: ${card.detail}")
            }

            "listSemesters" -> {
                val sems = executor.getAllSemesters()
                val arr = JSONArray()
                sems.forEach { s ->
                    arr.put(JSONObject().apply {
                        put("name", s.name)
                        put("startDate", s.startDate)
                        put("endDate", s.endDate)
                        put("isActive", s.isActive)
                    })
                }
                val json = JSONObject().apply {
                    put("count", sems.size)
                    put("semesters", arr)
                }
                val fallback = if (sems.isEmpty()) "No semesters found yet." else sems.joinToString("\n") { s ->
                    "• **${s.name}** (${s.startDate} to ${s.endDate})${if (s.isActive) " — Active" else ""}"
                }
                ToolExecutionResult(null, json, fallback)
            }

            "createSemester" -> {
                val semName = args["name"]?.trim().orEmpty()
                val start = args["startDate"]?.trim()?.takeIf { it.isNotBlank() }
                val end = args["endDate"]?.trim()?.takeIf { it.isNotBlank() }
                val makeActive = parseBoolArg(args["makeActive"], default = true)
                val card = executor.createSemester(semName, start, end, makeActive)
                val ok = card.icon != "⚠️"
                val json = JSONObject().apply {
                    put("status", if (ok) "success" else "error")
                    put("action", card.action)
                    put("detail", card.detail)
                    put("semesterName", semName)
                    put("active", makeActive && ok)
                }
                ToolExecutionResult(card, json, card.detail)
            }

            "switchSemester" -> {
                val semName = args["name"]?.trim().orEmpty()
                val card = executor.switchSemester(semName)
                val ok = card.icon != "⚠️"
                val json = JSONObject().apply {
                    put("status", if (ok) "success" else "error")
                    put("action", card.action)
                    put("detail", card.detail)
                    put("targetSemester", semName)
                }
                ToolExecutionResult(card, json, card.detail)
            }

            "deleteSemester" -> {
                val semName = args["name"]?.trim().orEmpty()
                val card = executor.stageConfirmation(
                    kind = PendingActionKind.DELETE_SEMESTER,
                    title = "Confirm Semester Deletion",
                    detail = "Delete semester \"$semName\" along with its courses, classes, attendance, tasks, and exams.",
                    warning = "This permanently removes the semester and cannot be undone.",
                    confirmLabel = "Delete Semester",
                    isDestructive = true
                ) {
                    executor.deleteSemester(semName)
                }
                val json = JSONObject().apply {
                    put("status", "awaiting_confirmation")
                    put("semesterName", semName)
                }
                ToolExecutionResult(card, json, "Please confirm deleting semester **$semName** on the card below.")
            }

            "batchImportTimetable" -> {
                val entriesRaw = args["entriesJson"] ?: "[]"
                val targetSemArg = args["targetSemesterName"]?.trim()?.takeIf { it.isNotBlank() }
                    ?: turnTargetSemesterHint
                val createIfMissing = parseBoolArg(args["createSemesterIfMissing"], default = targetSemArg != null)
                val activateSem = parseBoolArg(args["activateSemester"], default = true)
                val startDate = args["startDate"]?.trim()?.takeIf { it.isNotBlank() }
                val endDate = args["endDate"]?.trim()?.takeIf { it.isNotBlank() }
                val existingTargetSem = if (!targetSemArg.isNullOrBlank()) executor.resolveSemesterByName(targetSemArg) else null
                val willCreateSem = !targetSemArg.isNullOrBlank() && existingTargetSem == null && createIfMissing

                val parsedInputs = mutableListOf<ActionExecutor.BatchClassInput>()
                val parseResult = runCatching {
                    val arr = JSONArray(entriesRaw)
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val cName = obj.optString("courseName").trim()
                        val day = obj.optString("dayOfWeek").ifBlank { "Monday" }
                        val start = obj.optString("startTime").ifBlank { "09:00" }
                        val end = obj.optString("endTime").ifBlank { "10:00" }
                        if (cName.isNotEmpty()) {
                            parsedInputs += ActionExecutor.BatchClassInput(
                                courseName = cName,
                                shortName = obj.optString("shortName").takeIf { it.isNotBlank() },
                                professor = obj.optString("professor").takeIf { it.isNotBlank() },
                                dayOfWeek = day,
                                startTime = start,
                                endTime = end,
                                room = obj.optString("room").takeIf { it.isNotBlank() },
                                repeatMode = obj.optString("repeatMode", "weekly").ifBlank { "weekly" }
                            )
                        }
                    }
                }
                if (parseResult.isFailure) {
                    val errCard = ActionCard.ErrorCard(
                        reason = "Could not parse timetable entries JSON (${parseResult.exceptionOrNull()?.localizedMessage ?: "invalid JSON"}).",
                        canRetry = true
                    )
                    val json = JSONObject().apply {
                        put("status", "error")
                        put("reason", errCard.reason)
                    }
                    ToolExecutionResult(errCard, json, errCard.reason)
                } else {
                    val resolvedLabel = when {
                        willCreateSem -> "Create & switch to '$targetSemArg' and import ${parsedInputs.size} extracted class session(s)."
                        existingTargetSem != null -> "Import ${parsedInputs.size} extracted class session(s) into '${existingTargetSem.name}'${if (activateSem) " and make it active" else ""}."
                        !targetSemArg.isNullOrBlank() -> "Import ${parsedInputs.size} extracted class session(s) into '$targetSemArg' (note: semester not found yet)."
                        else -> "Import ${parsedInputs.size} extracted class session(s) into '$activeSemesterFallback' (active semester)."
                    }
                    val card = executor.stageConfirmation(
                        kind = PendingActionKind.BATCH_IMPORT_TIMETABLE,
                        title = if (willCreateSem) "Confirm New Semester & Import" else "Confirm Timetable Import",
                        detail = resolvedLabel,
                        confirmLabel = if (willCreateSem) "Create & Import" else "Import",
                        isDestructive = false
                    ) {
                        executor.batchImportTimetable(
                            inputs = parsedInputs,
                            targetSemesterName = targetSemArg,
                            createSemesterIfMissing = createIfMissing,
                            activateSemester = activateSem,
                            startDateHint = startDate,
                            endDateHint = endDate
                        )
                    }
                    val json = JSONObject().apply {
                        put("status", "awaiting_confirmation")
                        put("count", parsedInputs.size)
                        put("targetSemester", existingTargetSem?.name ?: targetSemArg ?: activeSemesterFallback)
                        put("willCreateSemester", willCreateSem)
                        put("activateSemester", activateSem)
                        put("confirmationDetail", resolvedLabel)
                    }
                    ToolExecutionResult(card, json, "Please confirm: **$resolvedLabel**")
                }
            }

            "getExamReadiness" -> {
                val course = args["courseName"]
                val card = executor.getExamReadiness(course)
                val arr = JSONArray()
                card.items.forEach { item ->
                    arr.put(JSONObject().apply {
                        put("course", item.courseName)
                        put("examTitle", item.examTitle ?: "")
                        put("daysUntil", item.daysUntil ?: -1)
                        put("completedTopics", item.completedTopics)
                        put("totalTopics", item.totalTopics)
                        put("scheduledRevisionBlocks", item.scheduledRevisionCount)
                        put("readinessScore", item.readinessScore)
                        put("status", item.statusLabel)
                    })
                }
                val json = JSONObject().apply {
                    put("summary", card.summary)
                    put("courses", arr)
                }
                ToolExecutionResult(card, json, card.summary)
            }

            "getWeeklyWorkload" -> {
                val card = executor.getWeeklyWorkload()
                val arr = JSONArray()
                card.days.forEach { d ->
                    arr.put(JSONObject().apply {
                        put("day", d.dayName)
                        put("classes", d.classCount)
                        put("minutes", d.totalMinutes)
                    })
                }
                val json = JSONObject().apply {
                    put("totalWeeklyHours", card.totalHours)
                    put("peakDay", card.peakDay ?: "")
                    put("lightestDay", card.lightestDay ?: "")
                    put("clashesCount", card.clashes.size)
                    put("clashes", JSONArray(card.clashes))
                    put("bestStudyWindow", card.bestStudyWindow ?: "")
                    put("days", arr)
                }
                val fallback = "Weekly load: **${"%.1f".format(card.totalHours)} hrs**" +
                    (card.peakDay?.let { " · Peak: **$it**" } ?: "") +
                    (if (card.clashes.isNotEmpty()) " · ⚠️ ${card.clashes.size} clash(es) found" else " · ✅ Zero clashes")
                ToolExecutionResult(card, json, fallback)
            }

            "getSyllabusStatus" -> {
                val course = args["courseName"]
                val card = executor.getSyllabusStatus(course)
                val json = JSONObject().apply {
                    put("course", card.courseName)
                    put("completedCount", card.completedCount)
                    put("totalCount", card.totalCount)
                    put("topics", JSONArray().apply {
                        card.topics.take(15).forEach { t ->
                            put(JSONObject().apply {
                                put("unit", t.unitTitle)
                                put("topic", t.topicTitle)
                                put("completed", t.isCompleted)
                            })
                        }
                    })
                }
                val fallback = "**${card.courseName} Syllabus:** ${card.completedCount}/${card.totalCount} topics completed."
                ToolExecutionResult(card, json, fallback)
            }

            "toggleSyllabusTopic" -> {
                val topicQuery = args["topicQuery"] ?: ""
                val course = args["courseName"]
                val completedArg = args["completed"]?.trim()?.lowercase()?.let { raw ->
                    when (raw) {
                        "true", "yes", "1" -> true
                        "false", "no", "0" -> false
                        else -> null
                    }
                }
                val card = executor.toggleSyllabusTopic(topicQuery, course, completedArg)
                val json = JSONObject().apply {
                    put("action", card.action)
                    put("detail", card.detail)
                }
                ToolExecutionResult(card, json, "${card.action}: ${card.detail}")
            }

            "addCourse" -> {
                val semesterName = args["semesterName"]?.trim()?.takeIf { it.isNotBlank() } ?: turnTargetSemesterHint
                val card = executor.addCourse(
                    nameHint = args["name"],
                    shortNameHint = args["shortName"],
                    professorHint = args["professor"],
                    roomHint = args["room"],
                    credits = args["credits"]?.toIntOrNull() ?: 3,
                    semesterName = semesterName
                )
                val ok = card.icon != "⚠️"
                val json = JSONObject().apply {
                    put("status", if (ok) "success" else "error")
                    put("semester", semesterName ?: activeSemesterFallback)
                    put("action", card.action)
                    put("detail", card.detail)
                }
                ToolExecutionResult(card, json, "${card.action}: ${card.detail}")
            }

            "updateCourseSettings" -> {
                val courseHint = args["courseName"]?.trim().orEmpty()
                val goal = args["minAttendanceGoal"]?.toIntOrNull()
                val room = args["room"]
                val prof = args["professor"]
                val changes = buildList {
                    if (goal != null) add("Goal: $goal%")
                    if (!room.isNullOrBlank()) add("Room: $room")
                    if (!prof.isNullOrBlank()) add("Professor: $prof")
                }.joinToString(" • ").ifBlank { "No changes specified" }
                val card = executor.stageConfirmation(
                    kind = PendingActionKind.UPDATE_COURSE_SETTINGS,
                    title = "Confirm Course Update",
                    detail = "$courseHint — $changes",
                    confirmLabel = "Apply Update",
                    isDestructive = false
                ) {
                    executor.updateCourseSettings(
                        courseHint = courseHint,
                        minAttendanceGoal = goal,
                        roomHint = room,
                        professorHint = prof
                    )
                }
                val json = JSONObject().apply {
                    put("status", "awaiting_confirmation")
                    put("course", courseHint)
                    put("changes", changes)
                }
                ToolExecutionResult(card, json, "Please confirm updating **$courseHint** ($changes).")
            }

            "addHoliday" -> {
                val date = args["date"] ?: LocalDate.now().toString()
                val reason = args["reason"] ?: "Holiday"
                val card = executor.addHoliday(date, reason)
                val json = JSONObject().apply {
                    put("action", card.action)
                    put("detail", card.detail)
                }
                ToolExecutionResult(card, json, "${card.action}: ${card.detail}")
            }

            "getHolidays" -> {
                val card = executor.getHolidays()
                val arr = JSONArray()
                card.holidays.forEach { h ->
                    arr.put(JSONObject().apply {
                        put("date", h.date)
                        put("reason", h.reason)
                        put("academic", h.isAcademic)
                    })
                }
                val json = JSONObject().apply { put("holidays", arr) }
                val fallback = if (card.holidays.isEmpty()) "No academic holidays recorded." else "You have ${card.holidays.size} holiday(s) marked:"
                ToolExecutionResult(card, json, fallback)
            }

            "removeHoliday" -> {
                val dateArg = args["date"]
                val reasonArg = args["reason"]
                val card = executor.stageConfirmation(
                    kind = PendingActionKind.REMOVE_HOLIDAY,
                    title = "Confirm Holiday Removal",
                    detail = listOfNotNull(dateArg?.takeIf { it.isNotBlank() }, reasonArg?.takeIf { it.isNotBlank() })
                        .joinToString(" • ").ifBlank { "Matching holiday" },
                    confirmLabel = "Remove",
                    isDestructive = true
                ) {
                    executor.removeHoliday(dateArg, reasonArg)
                }
                val json = JSONObject().apply {
                    put("status", "awaiting_confirmation")
                    put("detail", card.detail)
                }
                ToolExecutionResult(card, json, "Please confirm removing holiday: **${card.detail}**.")
            }

            "deleteTask" -> {
                val hint = args["titleHint"]?.trim().orEmpty()
                val card = executor.stageConfirmation(
                    kind = PendingActionKind.DELETE_TASK,
                    title = "Confirm Task Deletion",
                    detail = "Task matching \"$hint\"",
                    confirmLabel = "Delete",
                    isDestructive = true
                ) {
                    executor.deleteTask(hint)
                }
                val json = JSONObject().apply {
                    put("status", "awaiting_confirmation")
                    put("detail", card.detail)
                }
                ToolExecutionResult(card, json, "Please confirm deleting task matching **\"$hint\"**.")
            }

            "markExamDone" -> {
                val card = executor.markExamDone(args["titleHint"] ?: "")
                val json = JSONObject().apply {
                    put("action", card.action)
                    put("detail", card.detail)
                }
                ToolExecutionResult(card, json, "${card.action}: ${card.detail}")
            }

            "deleteExam" -> {
                val hint = args["titleHint"]?.trim().orEmpty()
                val card = executor.stageConfirmation(
                    kind = PendingActionKind.DELETE_EXAM,
                    title = "Confirm Exam Deletion",
                    detail = "Exam matching \"$hint\"",
                    confirmLabel = "Delete",
                    isDestructive = true
                ) {
                    executor.deleteExam(hint)
                }
                val json = JSONObject().apply {
                    put("status", "awaiting_confirmation")
                    put("detail", card.detail)
                }
                ToolExecutionResult(card, json, "Please confirm deleting exam matching **\"$hint\"**.")
            }

            else -> {
                val json = JSONObject().apply { put("status", "completed") }
                ToolExecutionResult(null, json, "Action completed.")
            }
        }
    }

    private fun getSuggestionsFor(toolName: String): List<String> = when (toolName) {
        "addClass" -> listOf("Today's schedule", "Analyze my week", "Show attendance")
        "batchImportTimetable" -> listOf("Analyze my week", "Today's schedule", "Revert back")
        "listSemesters", "createSemester", "switchSemester", "deleteSemester" -> listOf("Today's schedule", "Show courses", "Analyze my week")
        "deleteClasses" -> listOf("Revert back", "Today's schedule", "Show attendance")
        "revertLastAction" -> listOf("Today's schedule", "Show attendance", "Stats overview")
        "rescheduleClass" -> listOf("Revert back", "Analyze my week", "When am I free?")
        "getTodaySchedule" -> listOf("Daily briefing", "When am I free?", "Pending tasks")
        "getScheduleForDate" -> listOf("Today's schedule", "Upcoming exams", "Analyze my week")
        "getNextClass" -> listOf("Today's schedule", "When am I free?", "Show attendance")
        "getFreeTime" -> listOf("Exam readiness", "Pending tasks", "Next class")
        "getAttendanceSummary" -> listOf("Low attendance", "What if I skip tomorrow?", "Stats overview")
        "getLowAttendance" -> listOf("Full attendance", "What if I skip tomorrow?", "Today's schedule")
        "getStats" -> listOf("Daily briefing", "Exam readiness", "Analyze my week")
        "addTask", "markTaskDone" -> listOf("Pending tasks", "Today's schedule")
        "markAttendance" -> listOf("Show attendance", "Low attendance", "Today's schedule")
        "addExam" -> listOf("Exam readiness", "Upcoming exams", "Pending tasks")
        "simulateAttendance" -> listOf("Full attendance", "Today's schedule", "When am I free?")
        "reportClassCancelled" -> listOf("Pending tasks", "Today's schedule", "When am I free?")
        "swapClasses" -> listOf("Revert back", "Analyze my week", "Today's schedule")
        "declareHolidayRange" -> listOf("Revert back", "Today's schedule", "Show attendance")
        "saveSyllabusTopics" -> listOf("Exam readiness", "Generate revision plan", "Upcoming exams")
        "generateRevisionPlan", "getExamReadiness" -> listOf("Pending tasks", "When am I free?", "Today's schedule")
        "getWeeklyWorkload" -> listOf("Today's schedule", "Exam readiness", "Pending tasks")
        "getSyllabusStatus", "toggleSyllabusTopic" -> listOf("Exam readiness", "Generate revision plan", "Today's schedule")
        else -> listOf("Daily briefing", "Today's schedule", "Exam readiness", "Analyze my week")
    }
}
