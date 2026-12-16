package com.anish18.classflow.core.ai

import com.google.ai.client.generativeai.type.Schema
import com.google.ai.client.generativeai.type.Tool
import com.google.ai.client.generativeai.type.defineFunction

/**
 * Native Gemini Function Declarations for ClassFlow academic operations.
 */
object GeminiTools {

    val addClass = defineFunction(
        name = "addClass",
        description = "Add or schedule a class on the timetable. IMPORTANT: If the user did not specify whether this is a 'weekly' recurring class or a 'once' (one-time/today-only) class, DO NOT assume weekly—ask them first conversationally before calling this tool!",
        parameters = listOf(
            Schema.str("courseName", "Name or code of the course, e.g. CS 305, Artificial Intelligence, EP-302"),
            Schema.str("dayOfWeek", "Day of the week e.g. Monday, Tuesday, today"),
            Schema.str("startTime", "Start time in 24-hour HH:mm format e.g. 06:00, 09:00, 14:00"),
            Schema.str("endTime", "End time in 24-hour HH:mm format e.g. 07:00, 10:00, 15:00"),
            Schema.str("room", "Optional room, hall or lab name e.g. A13-1A"),
            Schema.str("repeatMode", "Repeat mode: 'weekly' (every week) or 'once' (one-time on specified date/today only)")
        ),
        requiredParameters = listOf("courseName", "dayOfWeek", "startTime", "endTime", "repeatMode")
    )

    val deleteClasses = defineFunction(
        name = "deleteClasses",
        description = "Delete or cancel classes from the timetable. Use scope='today' to delete/cancel only today's session (keeps other weeks intact), scope='date' for a specific date, scope='after_today' to delete all future classes after today, or scope='all' to delete all scheduled sessions for the course.",
        parameters = listOf(
            Schema.str("courseName", "Course name or course code e.g. Artificial Intelligence, AI, CS 305"),
            Schema.str("scope", "Deletion scope: 'today' (only today's session), 'date' (only on specified date), 'after_today' (all classes from today onwards), or 'all' (all sessions)"),
            Schema.str("dateStr", "Optional target date in YYYY-MM-DD or weekday format for 'date' scope")
        ),
        requiredParameters = listOf("courseName", "scope")
    )

    val revertLastAction = defineFunction(
        name = "revertLastAction",
        description = "Revert or undo the most recent timetable modification, deletion, cancellation, reschedule, or addition (e.g. 'revert back the deleted class', 'undo', 'bring back what I deleted'). Restores the schedule back to its previous state.",
        parameters = emptyList()
    )

    val rescheduleClass = defineFunction(
        name = "rescheduleClass",
        description = "Reschedule or move an existing class session to a new time or room (e.g. 'move today's AI class to 3 PM', 'shift tomorrow's class to 11 AM in Room A13-1A').",
        parameters = listOf(
            Schema.str("courseName", "Course name or course code e.g. AI, Artificial Intelligence"),
            Schema.str("targetDateOrDay", "Day or date being moved e.g. 'today', 'tomorrow', 'Monday', '2026-10-14'"),
            Schema.str("newStartTime", "New start time in 24-hour HH:mm format e.g. 15:00"),
            Schema.str("newEndTime", "New end time in 24-hour HH:mm format e.g. 16:00"),
            Schema.str("newRoom", "Optional new room e.g. A13-1A"),
            Schema.str("scope", "'only_today' (default) or 'all_future'")
        ),
        requiredParameters = listOf("courseName", "newStartTime")
    )

    val getTodaySchedule = defineFunction(
        name = "getTodaySchedule",
        description = "Get the student's complete timetable and classes for today",
        parameters = emptyList()
    )

    val getScheduleForDate = defineFunction(
        name = "getScheduleForDate",
        description = "Get timetable for a specific date or weekday (e.g. tomorrow, Wednesday, or 2026-10-15)",
        parameters = listOf(
            Schema.str("dateStr", "Target date in YYYY-MM-DD format or weekday name")
        ),
        requiredParameters = listOf("dateStr")
    )

    val getNextClass = defineFunction(
        name = "getNextClass",
        description = "Find the next upcoming class session today and its start time and room",
        parameters = emptyList()
    )

    val getFreeTime = defineFunction(
        name = "getFreeTime",
        description = "Find all free slots, breaks, and gaps in the student's schedule today",
        parameters = emptyList()
    )

    val getAttendanceSummary = defineFunction(
        name = "getAttendanceSummary",
        description = "Get attendance percentages, safe bunk count, or classes needed for course(s)",
        parameters = listOf(
            Schema.str("courseFilter", "Optional course name or code to filter, or empty for all courses")
        )
    )

    val getLowAttendance = defineFunction(
        name = "getLowAttendance",
        description = "Check which courses are currently below the required attendance threshold (e.g. < 75%)",
        parameters = emptyList()
    )

    val getStats = defineFunction(
        name = "getStats",
        description = "Get overall academic statistics including average attendance, courses count, pending tasks, and exams",
        parameters = emptyList()
    )

    val addTask = defineFunction(
        name = "addTask",
        description = "Add a new homework, assignment, study task, or todo to the student's task list.",
        parameters = listOf(
            Schema.str("title", "Title of the task or assignment"),
            Schema.str("courseName", "Optional associated course name or code"),
            Schema.str("dueDate", "Due date in YYYY-MM-DD format or 'today', 'tomorrow'"),
            Schema.str("priority", "Priority: 'high', 'medium', or 'low'")
        ),
        requiredParameters = listOf("title")
    )

    val markTaskDone = defineFunction(
        name = "markTaskDone",
        description = "Mark a pending task or assignment as completed",
        parameters = listOf(
            Schema.str("titleHint", "Title or keywords of the task to complete")
        ),
        requiredParameters = listOf("titleHint")
    )

    val markAttendance = defineFunction(
        name = "markAttendance",
        description = "Record attendance for a course (present, absent, cancelled) for today or a specific date",
        parameters = listOf(
            Schema.str("courseName", "Course name or course code"),
            Schema.str("status", "Attendance status: 'attended' (present), 'absent', or 'cancelled'"),
            Schema.str("date", "Date in YYYY-MM-DD format (defaults to today)")
        ),
        requiredParameters = listOf("courseName", "status")
    )

    val addExam = defineFunction(
        name = "addExam",
        description = "Schedule an upcoming exam, quiz, test, midterm, or final",
        parameters = listOf(
            Schema.str("title", "Exam title e.g. Midterm 1, Quiz 2"),
            Schema.str("courseName", "Associated course name or code"),
            Schema.str("examDate", "Date of the exam in YYYY-MM-DD format"),
            Schema.str("examTime", "Time of exam e.g. 10:00 AM"),
            Schema.str("examType", "Exam type: Midterm, Quiz, Final, Viva, Lab Exam"),
            Schema.str("location", "Room or hall for the exam")
        ),
        requiredParameters = listOf("title")
    )

    val simulateAttendance = defineFunction(
        name = "simulateAttendance",
        description = "Simulate attendance percentage impacts for hypothetical scenarios (e.g. 'What if I take Friday off?', 'What if I miss 3 classes of Math?', 'Can I bunk tomorrow's classes?'). Calculates projected percentages and warns if attendance will fall below target.",
        parameters = listOf(
            Schema.str("courseName", "Optional course name or code, or empty to evaluate all courses on that day/period"),
            Schema.str("scenarioDescription", "The what-if scenario description e.g. 'take Friday off', 'skip 2 classes', 'miss tomorrow'")
        ),
        requiredParameters = listOf("scenarioDescription")
    )

    val reportClassCancelled = defineFunction(
        name = "reportClassCancelled",
        description = "Report a class cancelled by the professor or department (e.g. 'Prof cancelled AI today', 'Physics class got cancelled'). Automatically marks session cancelled, calculates the newly opened free time gap, and suggests urgent pending tasks to study during the gap.",
        parameters = listOf(
            Schema.str("courseName", "Course name or course code"),
            Schema.str("reason", "Optional cancellation reason")
        ),
        requiredParameters = listOf("courseName")
    )

    val swapClasses = defineFunction(
        name = "swapClasses",
        description = "Swap timetable slots and classrooms of two courses (e.g. 'Swap Wednesday AI class with Friday Math class', 'Swap Math and Physics'). Updates the timetable and provides instant 1-tap undo.",
        parameters = listOf(
            Schema.str("course1Name", "First course name or code"),
            Schema.str("course2Name", "Second course name or code"),
            Schema.str("day1", "Optional day of first course (e.g. Wednesday)"),
            Schema.str("day2", "Optional day of second course (e.g. Friday)")
        ),
        requiredParameters = listOf("course1Name", "course2Name")
    )

    val declareHolidayRange = defineFunction(
        name = "declareHolidayRange",
        description = "Declare an entire date range of college holidays, fest, or closure (e.g. 'College closed from Thursday to Sunday for Tech Fest', 'Diwali break from Nov 1 to Nov 5'). Mutes all classes during that period without attendance penalties.",
        parameters = listOf(
            Schema.str("startDate", "Start date in YYYY-MM-DD or weekday/relative format e.g. Thursday, 2026-10-15"),
            Schema.str("endDate", "End date in YYYY-MM-DD or weekday/relative format e.g. Sunday, 2026-10-18"),
            Schema.str("reason", "Reason e.g. Tech Fest, College Symposium, Diwali Break")
        ),
        requiredParameters = listOf("startDate", "endDate")
    )

    val saveSyllabusTopics = defineFunction(
        name = "saveSyllabusTopics",
        description = "Save structured syllabus units and topics to a course's Syllabus Checklist after extracting them from an attached syllabus PDF/image or pasted text. topicsJson must be a JSON array string of objects with keys: unitTitle (string), topicTitle (string), estimatedMinutes (integer, optional, default 45).",
        parameters = listOf(
            Schema.str("courseName", "Course name or course code e.g. CS 305, Algorithms"),
            Schema.str("topicsJson", "JSON array of objects [{\"unitTitle\":\"Unit 1\",\"topicTitle\":\"BFS & DFS\",\"estimatedMinutes\":45}]"),
            Schema.str("examTitle", "Optional upcoming exam title to link topics to")
        ),
        requiredParameters = listOf("courseName", "topicsJson")
    )

    val generateRevisionPlan = defineFunction(
        name = "generateRevisionPlan",
        description = "Generate and schedule study/revision blocks for uncompleted syllabus topics into free timetable gaps ahead of upcoming exams.",
        parameters = listOf(
            Schema.str("courseName", "Course name or course code"),
            Schema.str("examTitle", "Optional exam title to prioritize linked topics")
        ),
        requiredParameters = listOf("courseName")
    )

    val allTools: Tool = Tool(
        listOf(
            addClass,
            deleteClasses,
            revertLastAction,
            rescheduleClass,
            getTodaySchedule,
            getScheduleForDate,
            getNextClass,
            getFreeTime,
            getAttendanceSummary,
            getLowAttendance,
            getStats,
            addTask,
            markTaskDone,
            markAttendance,
            addExam,
            simulateAttendance,
            reportClassCancelled,
            swapClasses,
            declareHolidayRange,
            saveSyllabusTopics,
            generateRevisionPlan
        )
    )
}
