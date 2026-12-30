package com.anish18.classflow

import com.anish18.classflow.core.ai.ActionCard
import com.anish18.classflow.core.ai.ActionCardJsonCodec
import com.anish18.classflow.core.ai.GeminiRestClient
import com.anish18.classflow.core.ai.GeminiTools
import com.anish18.classflow.core.ai.ActionExecutor
import com.anish18.classflow.core.ai.IntentParser
import com.anish18.classflow.core.ai.SemanticCourseMatcher
import com.anish18.classflow.core.ai.UserIntent
import com.anish18.classflow.core.data.model.Attendance
import com.anish18.classflow.core.data.model.AttendanceStatus
import com.anish18.classflow.core.data.model.ClassSession
import com.anish18.classflow.core.data.model.Course
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class FlowAiTest {

    @Test
    fun `intent parser recognizes daily briefing, exam readiness, workload audit, and syllabus topic intents`() {
        assertTrue(IntentParser.parse("Give me my daily briefing") is UserIntent.QueryDailyBriefing)
        assertTrue(IntentParser.parse("Check my exam readiness for CS305") is UserIntent.QueryExamReadiness)
        assertTrue(IntentParser.parse("Analyze my week and check clashes") is UserIntent.QueryWeeklyWorkload)
        assertTrue(IntentParser.parse("Show syllabus status for Algorithms") is UserIntent.QuerySyllabusStatus)

        val toggle = IntentParser.parse("Mark topic Backpropagation done in AI")
        assertTrue(toggle is UserIntent.ToggleSyllabusTopic)
        assertEquals(true, (toggle as UserIntent.ToggleSyllabusTopic).completed)

        val att = IntentParser.parse("Mark CS 305 present today")
        assertTrue(att is UserIntent.MarkAttendance)
        assertEquals(AttendanceStatus.PRESENT.value, (att as UserIntent.MarkAttendance).statusHint)
    }

    @Test
    fun `semantic course matcher resolves codes, acronyms, professors, and ambiguities accurately`() {
        val matcher = SemanticCourseMatcher()
        val ai = Course("1", "Artificial Intelligence", "CS-305", "Varun Dutt", 4, "A13", "#0A84FF", "sem1")
        val algo = Course("2", "Design of Algorithms", "CS-212", "Sood", 4, "B2", "#30D158", "sem1")
        val courses = listOf(ai, algo)

        val codeHit = matcher.findBestCourse(courses, "cs305")
        assertTrue(codeHit is SemanticCourseMatcher.MatchResult.ConfidentMatch)
        assertEquals("1", (codeHit as SemanticCourseMatcher.MatchResult.ConfidentMatch).course.id)

        val acronymHit = matcher.findBestCourse(courses, "AI")
        assertTrue(acronymHit is SemanticCourseMatcher.MatchResult.ConfidentMatch)
        assertEquals("1", (acronymHit as SemanticCourseMatcher.MatchResult.ConfidentMatch).course.id)

        val profHit = matcher.findBestCourse(courses, "Sood")
        assertTrue(profHit is SemanticCourseMatcher.MatchResult.ConfidentMatch)
        assertEquals("2", (profHit as SemanticCourseMatcher.MatchResult.ConfidentMatch).course.id)
    }

    @Test
    fun `attendance calculation excludes academic holidays from unmarked past sessions`() {
        val course = Course("c1", "Algorithms", "CS-212", "Sood", 4, "A13", "#0A84FF", "sem1", minAttendanceRequirement = 75)
        val mondaySession = ClassSession("s-mon", "c1", "Monday", "09:00", "10:00", "A13", "sem1", repeatMode = "weekly")

        // Sem range: Dec 7 (Mon) .. Dec 14 (Mon) -> two Mondays: 2026-12-07 and 2026-12-14
        // Attended on Dec 7, Academic Holiday on Dec 14 -> unmarked MUST be 0 and attendance 100%!
        val records = listOf(
            Attendance("a1", "s-mon", "c1", "2026-12-07", AttendanceStatus.PRESENT.value, "2026-12-07T09:00:00Z")
        )
        val row = ActionExecutor.computeCourseAttendanceRow(
            course = course,
            courseClasses = listOf(mondaySession),
            records = records,
            holidayDateSet = setOf("2026-12-14"),
            semStart = LocalDate.of(2026, 12, 7),
            semEnd = LocalDate.of(2026, 12, 20),
            today = LocalDate.of(2026, 12, 16),
            nowTime = LocalTime.of(12, 0)
        )

        assertEquals(1, row.presents)
        assertEquals(0, row.unmarked)
        assertEquals(1, row.total)
        assertEquals(100f, row.percentage, 0.01f)
    }

    @Test
    fun `weekly workload audit computes load, clashes, peak day, and longest gap`() {
        val c1 = Course("c1", "AI", "CS-305", "Dutt", 4, "A1", "#0A84FF", "sem1")
        val c2 = Course("c2", "ML", "CS-401", "Dutt", 4, "A2", "#FF375F", "sem1")
        val sessions = listOf(
            ClassSession("1", "c1", "Monday", "09:00", "11:00", "A1", "sem1"),
            ClassSession("2", "c2", "Monday", "10:30", "18:00", "A2", "sem1"), // Overlaps c1 and keeps Mon busy
            ClassSession("3", "c1", "Tuesday", "14:00", "15:00", "A1", "sem1") // Tuesday has 08:00-14:00 (6h) open gap
        )
        val audit = ActionExecutor.computeWeeklyAudit(sessions, mapOf("c1" to c1, "c2" to c2))

        assertEquals(10.5f, audit.totalHours, 0.01f)
        assertEquals(1, audit.clashes.size)
        assertTrue(audit.clashes.first().contains("Monday"))
        assertTrue(audit.peakDay?.startsWith("Mon") == true)
        assertTrue(audit.bestStudyWindow?.contains("Tuesday 08:00–14:00") == true)
    }

    @Test
    fun `exam readiness scores urgency vs completion accurately`() {
        val (urgentScore, urgentLabel) = ActionExecutor.computeExamReadinessScore(
            totalTopics = 10,
            completedTopics = 2,
            remainingMinutes = 360,
            daysUntil = 2,
            scheduledRevisions = 0,
            attendancePct = 80f,
            hasUpcomingExam = true
        )
        assertTrue(urgentScore < 40)
        assertEquals("Urgent Revision Needed", urgentLabel)

        val (readyScore, readyLabel) = ActionExecutor.computeExamReadinessScore(
            totalTopics = 10,
            completedTopics = 9,
            remainingMinutes = 45,
            daysUntil = 6,
            scheduledRevisions = 2,
            attendancePct = 90f,
            hasUpcomingExam = true
        )
        assertTrue(readyScore >= 80)
        assertEquals("Exam Ready", readyLabel)
    }

    @Test
    fun `intent parser handles phase 2 crud, settings, holiday, and syllabus save intents`() {
        val delTask = IntentParser.parse("Delete task OS Lab Report")
        assertTrue(delTask is UserIntent.DeleteTask)
        assertTrue((delTask as UserIntent.DeleteTask).titleHint.contains("OS Lab Report", ignoreCase = true))

        val delExam = IntentParser.parse("Delete exam Midterm")
        assertTrue(delExam is UserIntent.DeleteExam)
        assertTrue((delExam as UserIntent.DeleteExam).titleHint.contains("Midterm", ignoreCase = true))

        val completeExam = IntentParser.parse("Mark exam Quiz 1 done")
        assertTrue(completeExam is UserIntent.CompleteExam)
        assertTrue((completeExam as UserIntent.CompleteExam).titleHint.contains("Quiz 1", ignoreCase = true))

        val showHol = IntentParser.parse("Show holidays")
        assertTrue(showHol is UserIntent.QueryHolidays)

        val remHol = IntentParser.parse("Remove holiday Diwali")
        assertTrue(remHol is UserIntent.RemoveHoliday)
        val remIntent = remHol as UserIntent.RemoveHoliday
        assertTrue("${remIntent.reasonHint.orEmpty()} ${remIntent.dateHint.orEmpty()}".contains("Diwali", ignoreCase = true))

        val courseSettings = IntentParser.parse("Set CS305 goal to 85%")
        assertTrue(courseSettings is UserIntent.UpdateCourseSettings)
        val settingsIntent = courseSettings as UserIntent.UpdateCourseSettings
        assertEquals(85, settingsIntent.minAttendanceGoal)

        val syllabus = IntentParser.parse("Save syllabus topics for CS305:\nUnit 1: Processes\nUnit 2: Deadlocks")
        assertTrue(syllabus is UserIntent.SaveSyllabusText)
        assertTrue((syllabus as UserIntent.SaveSyllabusText).rawTopicsText.contains("Deadlocks"))
    }

    @Test
    fun `action card codec round trips rich cards and strips stale undo flags`() {
        val holidays = ActionCard.HolidaysCard(
            listOf(ActionCard.HolidayEntry("h1", "2026-12-25", "Winter Break", true))
        )
        val decodedHolidays = ActionCardJsonCodec.decode(ActionCardJsonCodec.encode(holidays), undoAvailable = true)
        assertEquals(holidays, decodedHolidays)

        val schedule = ActionCard.TodayScheduleCard(
            entries = listOf(
                ActionCard.ScheduleEntry(
                    courseName = "Operating Systems",
                    courseColor = "#0A84FF",
                    startTime = "09:00",
                    endTime = "10:00",
                    room = "A13",
                    isOngoing = true,
                    isPast = false,
                    isCancelled = false,
                    classId = "cls1",
                    courseId = "crs1",
                    dateStr = "2026-12-17",
                    attendanceStatus = "present"
                )
            ),
            dateLabel = "Today",
            holidayReason = "Foundation Day"
        )
        assertEquals(schedule, ActionCardJsonCodec.decode(ActionCardJsonCodec.encode(schedule), undoAvailable = false))

        val confirm = ActionCard.ConfirmationCard("Swapped", "CS305 <-> CS212", "🔄", canUndo = true)
        val decodedConfirm = ActionCardJsonCodec.decode(ActionCardJsonCodec.encode(confirm), undoAvailable = false)
            as? ActionCard.ConfirmationCard
        assertNotNull(decodedConfirm)
        assertFalse(decodedConfirm!!.canUndo)

        val swap = ActionCard.SwapClassesCard("CS305", "09:00", "CS212", "11:00", canUndo = true)
        val decodedSwap = ActionCardJsonCodec.decode(ActionCardJsonCodec.encode(swap), undoAvailable = false)
            as? ActionCard.SwapClassesCard
        assertFalse(decodedSwap!!.canUndo)

        val range = ActionCard.HolidayRangeCard("Winter Break", "2026-12-24 to 2026-12-30", 7, 10, canUndo = true)
        val decodedRange = ActionCardJsonCodec.decode(ActionCardJsonCodec.encode(range), undoAvailable = false)
            as? ActionCard.HolidayRangeCard
        assertFalse(decodedRange!!.canUndo)
    }

    @Test
    fun `greeting regex avoids hijacking academic commands and semantic matcher flags high-score ambiguity`() {
        assertTrue(IntentParser.parse("Hi!") is UserIntent.Greeting)
        assertFalse(IntentParser.parse("hi check algorithms attendance") is UserIntent.Greeting)
        assertTrue(IntentParser.parse("check algorithms attendance") is UserIntent.QueryAttendance)

        val cs201 = Course("1", "Applied Computing I", "CS-201", "Dr. Rao", 3, "B1", "#111111", "sem1")
        val cs202 = Course("2", "Applied Computing II", "CS-202", "Dr. Sen", 3, "B2", "#222222", "sem1")
        val res = SemanticCourseMatcher().findBestCourse(listOf(cs201, cs202), "Applied Computing")
        assertTrue(res is SemanticCourseMatcher.MatchResult.Ambiguous)
    }

    @Test
    fun `gemini rest tools expose all 40 declarations and parse function calls preserving signatures`() {
        val decls = GeminiTools.functionDeclarationsJson
        assertEquals(40, decls.length())
        val names = (0 until decls.length()).map { decls.getJSONObject(it).getString("name") }.toSet()
        assertTrue("deleteClasses" in names)
        assertTrue("batchImportTimetable" in names)
        assertTrue("getTodaySchedule" in names)
        assertTrue("listSemesters" in names)
        assertTrue("createSemester" in names)
        assertTrue("switchSemester" in names)
        assertTrue("deleteSemester" in names)

        val batchProps = (0 until decls.length())
            .map { decls.getJSONObject(it) }
            .first { it.getString("name") == "batchImportTimetable" }
            .getJSONObject("parameters")
            .getJSONObject("properties")
        assertTrue(batchProps.has("targetSemesterName"))
        assertTrue(batchProps.has("createSemesterIfMissing"))
        assertTrue(batchProps.has("activateSemester"))

        val sample = """
            {
              "candidates": [{
                "content": {
                  "role": "model",
                  "parts": [
                    {"text": "internal thought", "thought": true},
                    {"text": "Checking your schedule."},
                    {"functionCall": {"name": "deleteClasses", "args": {"courseName": "CS-305", "scope": "today"}}, "thoughtSignature": "sig123"}
                  ]
                }
              }]
            }
        """.trimIndent()
        val parsed = GeminiRestClient.parseResponse(sample)
        assertEquals("Checking your schedule.", parsed.text)
        assertEquals(1, parsed.functionCalls.size)
        assertEquals("deleteClasses", parsed.functionCalls[0].name)
        assertEquals("CS-305", parsed.functionCalls[0].args["courseName"])
        assertEquals("today", parsed.functionCalls[0].args["scope"])
        assertEquals("sig123", parsed.modelContent!!.getJSONArray("parts").getJSONObject(2).getString("thoughtSignature"))
    }

    @Test
    fun `intent parser understands semester creation, switching, and casual student shorthand`() {
        val createSem = IntentParser.parse("create new sem 7 and add these courses and slots")
        assertTrue(createSem is UserIntent.CreateSemester)
        assertEquals("Semester 7", (createSem as UserIntent.CreateSemester).name)

        val createOrdinal = IntentParser.parse("start 8th sem")
        assertTrue(createOrdinal is UserIntent.CreateSemester)
        assertEquals("Semester 8", (createOrdinal as UserIntent.CreateSemester).name)

        val switchSem = IntentParser.parse("switch to sem 5")
        assertTrue(switchSem is UserIntent.SwitchSemester)
        assertEquals("Semester 5", (switchSem as UserIntent.SwitchSemester).nameHint)

        assertTrue(IntentParser.parse("show my sems") is UserIntent.QuerySemesters)
        assertTrue(IntentParser.parse("show tt for tmrw") is UserIntent.QueryScheduleForDate)
        assertTrue(IntentParser.parse("check CS-305 attendence") is UserIntent.QueryAttendance)
        val hwTask = IntentParser.parse("add hw submit lab report due tmrw")
        assertTrue(hwTask is UserIntent.AddTask)
        assertEquals("submit lab report", (hwTask as UserIntent.AddTask).title)
        assertFalse(IntentParser.isOffTopic("sem 7 tt"))
    }

    @Test
    fun `markdown block parser turns horizontal rules into dividers and keeps fenced code blocks`() {
        val blocks = com.anish18.classflow.features.assistant.parseMarkdownBlocks(
            "Intro\n---\n---\n```kotlin\nval x = 1\n```\nDone"
        )
        assertEquals(
            listOf(
                com.anish18.classflow.features.assistant.MarkdownBlock.TextBlock("Intro"),
                com.anish18.classflow.features.assistant.MarkdownBlock.Divider,
                com.anish18.classflow.features.assistant.MarkdownBlock.CodeBlock("val x = 1"),
                com.anish18.classflow.features.assistant.MarkdownBlock.TextBlock("Done")
            ),
            blocks
        )
    }
}
