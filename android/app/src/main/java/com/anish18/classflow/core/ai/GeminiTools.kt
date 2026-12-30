package com.anish18.classflow.core.ai

import org.json.JSONArray
import org.json.JSONObject

internal data class ToolParamSpec(
    val name: String,
    val type: String,
    val description: String
)

private object Schema {
    fun str(name: String, description: String) = ToolParamSpec(name, "STRING", description)
    fun int(name: String, description: String) = ToolParamSpec(name, "INTEGER", description)
    fun bool(name: String, description: String) = ToolParamSpec(name, "BOOLEAN", description)
}

private fun defineFunction(
    name: String,
    description: String,
    parameters: List<ToolParamSpec>,
    requiredParameters: List<String> = emptyList()
): JSONObject = JSONObject().apply {
    put("name", name)
    put("description", description)
    if (parameters.isNotEmpty()) {
        val props = JSONObject()
        parameters.forEach { param ->
            props.put(
                param.name,
                JSONObject()
                    .put("type", param.type)
                    .put("description", param.description)
            )
        }
        put(
            "parameters",
            JSONObject()
                .put("type", "OBJECT")
                .put("properties", props)
                .apply {
                    if (requiredParameters.isNotEmpty()) {
                        put("required", JSONArray(requiredParameters))
                    }
                }
        )
    }
}

/**
 * Native Gemini Function Declarations for ClassFlow academic operations.
 *
 * NOTE: Destructive and batch mutation tools stage a two-step user confirmation card
 * instead of modifying the database immediately.
 */
object GeminiTools {

    val addClass = defineFunction(
        name = "addClass",
        description = "Add or schedule a single class on the timetable. IMPORTANT: If the user did not specify whether this is 'weekly' or 'once' (one-time/today-only), DO NOT assume weekly—ask them first conversationally before calling this tool!",
        parameters = listOf(
            Schema.str("courseName", "Name or code of the course, e.g. CS 305, Artificial Intelligence, EP-302"),
            Schema.str("dayOfWeek", "Day of the week: one of Monday, Tuesday, Wednesday, Thursday, Friday, Saturday, Sunday, or YYYY-MM-DD"),
            Schema.str("startTime", "Start time in 24-hour HH:mm format e.g. 06:00, 09:00, 14:00"),
            Schema.str("endTime", "End time in 24-hour HH:mm format (must be after startTime) e.g. 07:00, 10:00, 15:00"),
            Schema.str("room", "Optional room, hall or lab name e.g. A13-1A"),
            Schema.str("repeatMode", "Repeat mode: must be 'weekly' or 'once'"),
            Schema.str("semesterName", "Optional target semester name e.g. 'Semester 7' (defaults to active semester)")
        ),
        requiredParameters = listOf("courseName", "dayOfWeek", "startTime", "endTime", "repeatMode")
    )

    val deleteClasses = defineFunction(
        name = "deleteClasses",
        description = "Stage a confirmation card to delete or cancel classes from the timetable. Does NOT execute immediately — the user must tap Confirm on the card. scope must be one of: 'today', 'date', 'after_today', 'all'.",
        parameters = listOf(
            Schema.str("courseName", "Course name or course code e.g. Artificial Intelligence, AI, CS 305"),
            Schema.str("scope", "Allowed values: 'today', 'date', 'after_today', 'all'"),
            Schema.str("dateStr", "Optional target date in YYYY-MM-DD or weekday format for 'date' scope")
        ),
        requiredParameters = listOf("courseName", "scope")
    )

    val revertLastAction = defineFunction(
        name = "revertLastAction",
        description = "Revert or undo the most recent timetable modification, deletion, cancellation, reschedule, or addition.",
        parameters = emptyList()
    )

    val rescheduleClass = defineFunction(
        name = "rescheduleClass",
        description = "Reschedule or move an existing class session to a new time or room.",
        parameters = listOf(
            Schema.str("courseName", "Course name or course code e.g. AI, Artificial Intelligence"),
            Schema.str("targetDateOrDay", "Day or date being moved e.g. 'today', 'tomorrow', 'Monday', '2026-10-14'"),
            Schema.str("newStartTime", "New start time in 24-hour HH:mm format e.g. 15:00"),
            Schema.str("newEndTime", "New end time in 24-hour HH:mm format (after newStartTime) e.g. 16:00"),
            Schema.str("newRoom", "Optional new room e.g. A13-1A"),
            Schema.str("scope", "Allowed values: 'only_today' (default) or 'all_future'")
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
        description = "Find all remaining free slots, breaks, and gaps in the student's schedule today",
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
        description = "Check which courses are currently below their required attendance threshold",
        parameters = emptyList()
    )

    val getStats = defineFunction(
        name = "getStats",
        description = "Get overall academic statistics including attendance, courses count, pending tasks, and exams",
        parameters = emptyList()
    )

    val addTask = defineFunction(
        name = "addTask",
        description = "Add a new homework, assignment, study task, or todo to the student's task list.",
        parameters = listOf(
            Schema.str("title", "Title of the task or assignment"),
            Schema.str("courseName", "Optional associated course name or code"),
            Schema.str("dueDate", "Due date in YYYY-MM-DD format or 'today', 'tomorrow'"),
            Schema.str("priority", "Allowed values: 'high', 'medium', 'low'")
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
        description = "Record attendance for a course (present, absent, or cancelled) for today or a specific date",
        parameters = listOf(
            Schema.str("courseName", "Course name or course code"),
            Schema.str("status", "Allowed values: 'present', 'absent', 'cancelled'"),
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
            Schema.str("examType", "Allowed values: 'Midterm', 'Quiz', 'Final', 'Viva', 'Lab Exam'"),
            Schema.str("location", "Room or hall for the exam")
        ),
        requiredParameters = listOf("title")
    )

    val simulateAttendance = defineFunction(
        name = "simulateAttendance",
        description = "Simulate attendance percentage impacts for hypothetical scenarios (e.g. 'What if I take Friday off?', 'What if I miss 3 classes of Math?').",
        parameters = listOf(
            Schema.str("courseName", "Optional course name or code, or empty to evaluate all courses on that day/period"),
            Schema.str("scenarioDescription", "The what-if scenario description e.g. 'take Friday off', 'skip 2 classes', 'miss tomorrow'")
        ),
        requiredParameters = listOf("scenarioDescription")
    )

    val reportClassCancelled = defineFunction(
        name = "reportClassCancelled",
        description = "Report a class cancelled by the professor or department. Marks session cancelled, calculates opened gap, and suggests a pending task.",
        parameters = listOf(
            Schema.str("courseName", "Course name or course code"),
            Schema.str("reason", "Optional cancellation reason")
        ),
        requiredParameters = listOf("courseName")
    )

    val swapClasses = defineFunction(
        name = "swapClasses",
        description = "Swap timetable slots and classrooms of two distinct courses with 1-tap undo.",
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
        description = "Stage a confirmation card to declare a date range (max 60 days) of academic holidays. Does NOT execute immediately — the user must tap Confirm. Existing attendance records are preserved.",
        parameters = listOf(
            Schema.str("startDate", "Start date in YYYY-MM-DD or weekday/relative format e.g. Thursday, 2026-10-15"),
            Schema.str("endDate", "End date in YYYY-MM-DD or weekday/relative format e.g. Sunday, 2026-10-18"),
            Schema.str("reason", "Reason e.g. Tech Fest, College Symposium, Diwali Break")
        ),
        requiredParameters = listOf("startDate", "endDate")
    )

    val saveSyllabusTopics = defineFunction(
        name = "saveSyllabusTopics",
        description = "Stage a confirmation card to save extracted syllabus units and topics to a course. Does NOT write until the user taps Confirm.",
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

    val batchImportTimetable = defineFunction(
        name = "batchImportTimetable",
        description = "Stage a confirmation card to batch import multiple class sessions (and auto-create courses) from an attached timetable or multi-line list. Supports targeting or creating a brand-new semester atomically (e.g. 'create new sem 7 and add these courses and slots')! Does NOT write until the user taps Confirm.",
        parameters = listOf(
            Schema.str("entriesJson", "JSON array of class objects [{\"courseName\":\"Operating Systems\",\"shortName\":\"CS305\",\"professor\":\"Dr. Rao\",\"dayOfWeek\":\"Monday\",\"startTime\":\"09:00\",\"endTime\":\"10:00\",\"room\":\"A13-1A\",\"repeatMode\":\"weekly\"}]"),
            Schema.str("targetSemesterName", "Optional destination semester name e.g. 'Semester 7'. MUST be set when the user names a specific or new semester so classes never import into the wrong active semester."),
            Schema.bool("createSemesterIfMissing", "Set true if the user asked to create a new semester (e.g. 'create new sem 7 and add these')."),
            Schema.bool("activateSemester", "Set true (default) to switch to targetSemesterName when importing."),
            Schema.str("startDate", "Optional ISO YYYY-MM-DD start date when creating a new semester."),
            Schema.str("endDate", "Optional ISO YYYY-MM-DD end date when creating a new semester.")
        ),
        requiredParameters = listOf("entriesJson")
    )

    val listSemesters = defineFunction(
        name = "listSemesters",
        description = "List all semesters in ClassFlow with their active status and date range.",
        parameters = emptyList(),
        requiredParameters = emptyList()
    )

    val createSemester = defineFunction(
        name = "createSemester",
        description = "Create a new semester (e.g. 'Semester 7', 'Fall 2026') and optionally switch to it. For 'create new sem X and import/add these classes from photo', prefer passing targetSemesterName + createSemesterIfMissing=true directly to batchImportTimetable instead.",
        parameters = listOf(
            Schema.str("name", "Semester name e.g. 'Semester 7', 'Fall 2026'"),
            Schema.str("startDate", "Optional ISO YYYY-MM-DD start date"),
            Schema.str("endDate", "Optional ISO YYYY-MM-DD end date"),
            Schema.bool("makeActive", "Whether to immediately activate this semester (default true)")
        ),
        requiredParameters = listOf("name")
    )

    val switchSemester = defineFunction(
        name = "switchSemester",
        description = "Switch the active semester (supports shorthand like 'sem 5', 'Semester 7', '5th sem').",
        parameters = listOf(
            Schema.str("name", "Target semester name or shorthand e.g. 'Semester 5', 'sem 7'")
        ),
        requiredParameters = listOf("name")
    )

    val deleteSemester = defineFunction(
        name = "deleteSemester",
        description = "Stage a destructive confirmation card to delete a semester and its data. Does NOT execute until the user taps Confirm.",
        parameters = listOf(
            Schema.str("name", "Name of the semester to delete")
        ),
        requiredParameters = listOf("name")
    )

    val getExamReadiness = defineFunction(
        name = "getExamReadiness",
        description = "Audit upcoming exam readiness combining days remaining, syllabus completion %, scheduled revision study blocks, and current attendance safety.",
        parameters = listOf(
            Schema.str("courseName", "Optional course name or code to focus on a single subject")
        ),
        requiredParameters = emptyList()
    )

    val getWeeklyWorkload = defineFunction(
        name = "getWeeklyWorkload",
        description = "Analyze full Monday-to-Sunday weekly class hours, peak and light days, overlapping timetable clashes, and the longest open daytime study window.",
        parameters = emptyList(),
        requiredParameters = emptyList()
    )

    val getSyllabusStatus = defineFunction(
        name = "getSyllabusStatus",
        description = "Inspect syllabus units, topics, completion progress, and estimated remaining minutes for a course.",
        parameters = listOf(
            Schema.str("courseName", "Course name or course code e.g. Algorithms, CS305")
        ),
        requiredParameters = emptyList()
    )

    val toggleSyllabusTopic = defineFunction(
        name = "toggleSyllabusTopic",
        description = "Check off or reopen a syllabus unit/topic as completed or pending.",
        parameters = listOf(
            Schema.str("topicQuery", "Topic or unit title keyword"),
            Schema.str("courseName", "Optional course name or code"),
            Schema.str("completed", "Allowed values: 'true' (completed) or 'false' (pending)")
        ),
        requiredParameters = listOf("topicQuery")
    )

    val getUpcomingTasks = defineFunction(
        name = "getUpcomingTasks",
        description = "Get pending homework, assignments, and tasks (with IDs, due dates, and priorities).",
        parameters = emptyList(),
        requiredParameters = emptyList()
    )

    val getUpcomingExams = defineFunction(
        name = "getUpcomingExams",
        description = "Get upcoming quizzes, midterms, finals, and exam dates (with IDs and countdowns).",
        parameters = emptyList(),
        requiredParameters = emptyList()
    )

    val addCourse = defineFunction(
        name = "addCourse",
        description = "Create a new academic course in the active semester (or a specified semester).",
        parameters = listOf(
            Schema.str("name", "Course full name e.g. Distributed Systems"),
            Schema.str("shortName", "Course code e.g. CS-402"),
            Schema.str("professor", "Optional professor or instructor name"),
            Schema.str("room", "Optional default room"),
            Schema.int("credits", "Credit hours (1-10), default 3"),
            Schema.str("semesterName", "Optional target semester name e.g. 'Semester 7' (defaults to active semester)")
        ),
        requiredParameters = listOf("name")
    )

    val updateCourseSettings = defineFunction(
        name = "updateCourseSettings",
        description = "Stage a confirmation card to update a course's minimum attendance requirement goal (60-100%), default room, or professor. Does NOT execute until confirmed.",
        parameters = listOf(
            Schema.str("courseName", "Course name or code"),
            Schema.int("minAttendanceGoal", "Optional new minimum attendance target percentage (60-100)"),
            Schema.str("room", "Optional updated default classroom"),
            Schema.str("professor", "Optional updated instructor name")
        ),
        requiredParameters = listOf("courseName")
    )

    val addHoliday = defineFunction(
        name = "addHoliday",
        description = "Mark a single date as an academic holiday without wiping existing attendance rows.",
        parameters = listOf(
            Schema.str("date", "YYYY-MM-DD, 'today', 'tomorrow', or weekday"),
            Schema.str("reason", "Holiday reason e.g. Republic Day")
        ),
        requiredParameters = listOf("date", "reason")
    )

    val getHolidays = defineFunction(
        name = "getHolidays",
        description = "List all marked academic holidays.",
        parameters = emptyList(),
        requiredParameters = emptyList()
    )

    val removeHoliday = defineFunction(
        name = "removeHoliday",
        description = "Stage a confirmation card to remove an academic holiday by date or reason. Does NOT execute until confirmed.",
        parameters = listOf(
            Schema.str("date", "Optional YYYY-MM-DD, 'today', 'tomorrow', or weekday"),
            Schema.str("reason", "Optional holiday name keyword")
        ),
        requiredParameters = emptyList()
    )

    val deleteTask = defineFunction(
        name = "deleteTask",
        description = "Stage a confirmation card to delete a task or assignment by title keyword. Does NOT execute until confirmed.",
        parameters = listOf(
            Schema.str("titleHint", "Task title keyword to delete")
        ),
        requiredParameters = listOf("titleHint")
    )

    val markExamDone = defineFunction(
        name = "markExamDone",
        description = "Mark an upcoming exam as completed.",
        parameters = listOf(
            Schema.str("titleHint", "Exam title keyword")
        ),
        requiredParameters = listOf("titleHint")
    )

    val deleteExam = defineFunction(
        name = "deleteExam",
        description = "Stage a confirmation card to delete an exam by title keyword. Does NOT execute until confirmed.",
        parameters = listOf(
            Schema.str("titleHint", "Exam title keyword")
        ),
        requiredParameters = listOf("titleHint")
    )

    val allToolDeclarations: List<JSONObject> = listOf(
            addClass,
            batchImportTimetable,
            listSemesters,
            createSemester,
            switchSemester,
            deleteSemester,
            addCourse,
            updateCourseSettings,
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
            getUpcomingTasks,
            getUpcomingExams,
            addTask,
            markTaskDone,
            deleteTask,
            markAttendance,
            addExam,
            markExamDone,
            deleteExam,
            simulateAttendance,
            reportClassCancelled,
            swapClasses,
            addHoliday,
            getHolidays,
            removeHoliday,
            declareHolidayRange,
            saveSyllabusTopics,
            generateRevisionPlan,
            getExamReadiness,
            getWeeklyWorkload,
            getSyllabusStatus,
            toggleSyllabusTopic
        )

    val functionDeclarationsJson: JSONArray by lazy {
        JSONArray().apply { allToolDeclarations.forEach { put(it) } }
    }
}
