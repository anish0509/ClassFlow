package com.anish18.classflow.core.ai

import com.anish18.classflow.core.ai.ActionExecutor.UndoAction
import com.anish18.classflow.core.data.model.Course
import com.anish18.classflow.core.data.model.SyllabusTopic
import com.anish18.classflow.core.data.util.RevisionPlanScheduler
import java.time.LocalDate
import java.time.LocalTime
import java.util.UUID
import kotlinx.coroutines.flow.first
import org.json.JSONArray

/**
 * Course, syllabus, and revision-plan mutations for Flow AI's ActionExecutor.
 */
suspend fun ActionExecutor.addCourse(
    nameHint: String?,
    shortNameHint: String?,
    professorHint: String?,
    roomHint: String?,
    credits: Int,
    semesterName: String? = null
): ActionCard.ConfirmationCard {
    val targetSemester = if (!semesterName.isNullOrBlank()) {
        resolveSemesterByName(semesterName)
            ?: return ActionCard.ConfirmationCard(
                action = "Semester Not Found",
                detail = "Semester \"$semesterName\" doesn't exist yet. Create it first (e.g. \"create new $semesterName\").",
                icon = "⚠️"
            )
    } else {
        getOrCreateActiveSemester()
            ?: return ActionCard.ConfirmationCard("No Active Semester", "Please set up a semester first.")
    }

    val existing = repo.getCoursesBySemester(targetSemester.id)
    val name = nameHint?.ifBlank { null } ?: "New Course ${existing.size + 1}"
    val shortName = shortNameHint ?: name.split(" ").mapNotNull { it.firstOrNull()?.uppercase() }.joinToString("").take(6)
    val color = vibrantColors[existing.size % vibrantColors.size]

    val course = Course(
        id = UUID.randomUUID().toString(),
        name = name,
        shortName = shortName.ifBlank { name.take(6) },
        professor = professorHint ?: "Instructor TBA",
        credits = credits.coerceIn(1, 10),
        room = roomHint ?: "TBA",
        color = color,
        semesterId = targetSemester.id,
        minAttendanceRequirement = 75
    )
    repo.insertCourse(course)

    return ActionCard.ConfirmationCard(
        action = "Course Added ✓",
        detail = "${course.name} (${course.shortName}) in ${targetSemester.name} · ${course.credits} Credits · 75% Target"
    )
}

suspend fun ActionExecutor.saveSyllabusTopics(
    courseName: String,
    topicsJson: String,
    examTitle: String? = null
): ActionCard.ConfirmationCard {
    val activeSemester = getOrCreateActiveSemester()
    val courses = if (activeSemester != null) repo.getCoursesBySemester(activeSemester.id) else emptyList()
    val course = if (courseName.isNotBlank()) {
        findCourseFuzzy(courses, courseName)
            ?: return ActionCard.ConfirmationCard("Course Not Found", "Could not find a matching course for \"$courseName\".", "⚠️")
    } else {
        courses.firstOrNull()
            ?: return ActionCard.ConfirmationCard("No Course Found", "Please create a course first before saving syllabus topics.", "⚠️")
    }

    val exams = if (activeSemester != null) examRepo.getExamsForSemester(activeSemester.id).first() else emptyList()
    val matchedExam = examTitle?.takeIf { it.isNotBlank() }?.let { hint ->
        exams.firstOrNull {
            it.courseId == course.id &&
                (it.title.contains(hint, ignoreCase = true) || hint.contains(it.title, ignoreCase = true))
        }
    }

    val existing = repo.getSyllabusTopicsForCourse(course.id)
    val existingKeys = existing.map { "${it.unitTitle.lowercase()}|${it.topicTitle.lowercase()}" }.toMutableSet()
    var nextOrder = (existing.maxOfOrNull { it.sortOrder } ?: -1) + 1

    val parsed = mutableListOf<SyllabusTopic>()
    val trimmed = topicsJson.trim()
    if (trimmed.startsWith("[")) {
        runCatching {
            val arr = JSONArray(trimmed)
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val unit = obj.optString("unitTitle").ifBlank { obj.optString("unit", "Unit 1") }.trim()
                val topic = obj.optString("topicTitle").ifBlank { obj.optString("topic", obj.optString("title")) }.trim()
                val mins = obj.optInt("estimatedMinutes", 45).coerceIn(15, 180)
                if (topic.isNotEmpty() && existingKeys.add("${unit.lowercase()}|${topic.lowercase()}")) {
                    parsed += SyllabusTopic(
                        courseId = course.id,
                        unitTitle = unit,
                        topicTitle = topic,
                        linkedExamId = matchedExam?.id?.toString(),
                        estimatedMinutes = mins,
                        sortOrder = nextOrder++
                    )
                }
            }
        }
    }

    if (parsed.isEmpty()) {
        trimmed.split("\n", ";").map { it.trim().trimStart('-', '*', '•', ' ') }
            .filter { it.length >= 2 }
            .forEach { rawLine ->
                val parts = rawLine.split(":", limit = 2)
                val unit = if (parts.size == 2 && parts[0].length <= 32) parts[0].trim() else "Unit 1"
                val topic = if (parts.size == 2 && parts[0].length <= 32) parts[1].trim() else rawLine
                if (topic.isNotEmpty() && existingKeys.add("${unit.lowercase()}|${topic.lowercase()}")) {
                    parsed += SyllabusTopic(
                        courseId = course.id,
                        unitTitle = unit,
                        topicTitle = topic,
                        linkedExamId = matchedExam?.id?.toString(),
                        estimatedMinutes = 45,
                        sortOrder = nextOrder++
                    )
                }
            }
    }

    if (parsed.isEmpty()) {
        return ActionCard.ConfirmationCard("Nothing New Added", "Those syllabus topics are already in ${course.shortName}.", "ℹ️")
    }

    repo.insertSyllabusTopics(parsed)
    val examNote = matchedExam?.let { " linked to ${it.title}" } ?: ""
    return ActionCard.ConfirmationCard(
        action = "Saved ${parsed.size} Syllabus Topics",
        detail = "Added ${parsed.size} topics to ${course.shortName} (${course.name})$examNote."
    )
}


suspend fun ActionExecutor.generateRevisionPlan(
    courseName: String,
    examTitle: String? = null
): ActionCard.ConfirmationCard {
    val activeSemester = getOrCreateActiveSemester()
    val courses = if (activeSemester != null) repo.getCoursesBySemester(activeSemester.id) else emptyList()
    val course = findCourseFuzzy(courses, courseName)
        ?: return ActionCard.ConfirmationCard("Course Not Found", "Could not find a matching course for \"$courseName\".", "⚠️")

    val card = generateRevisionPlanForCourse(course, examTitle)
    return card ?: ActionCard.ConfirmationCard(
        action = "No Pending Topics",
        detail = "Add uncompleted syllabus topics to ${course.shortName} first so I can schedule study blocks into free gaps.",
        icon = "📚"
    )
}


suspend fun ActionExecutor.generateRevisionPlanIfTopicsExist(course: Course): ActionCard.ConfirmationCard? {
    val topics = repo.getSyllabusTopicsForCourse(course.id)
    if (topics.none { !it.isCompleted }) return null
    return generateRevisionPlanForCourse(course, null)
}


internal suspend fun ActionExecutor.generateRevisionPlanForCourse(
    course: Course,
    examTitle: String?
): ActionCard.ConfirmationCard? {
    val topics = repo.getSyllabusTopicsForCourse(course.id)
    if (topics.none { !it.isCompleted }) return null

    val activeSemester = getOrCreateActiveSemester()
    val allClasses = if (activeSemester != null) repo.getClassesBySemester(activeSemester.id) else emptyList()
    val allExams = if (activeSemester != null) examRepo.getExamsForSemester(activeSemester.id).first() else emptyList()
    val courseExams = allExams.filter { it.courseId == course.id }
    val targetExamId = examTitle?.takeIf { it.isNotBlank() }?.let { hint ->
        courseExams.firstOrNull {
            it.title.contains(hint, ignoreCase = true) || hint.contains(it.title, ignoreCase = true)
        }?.id?.toString()
    }

    val scheduledTasks = RevisionPlanScheduler.planRevisionTasks(
        today = LocalDate.now(),
        nowTime = LocalTime.now(),
        course = course,
        topics = topics,
        courseExams = courseExams,
        allClasses = allClasses,
        allAttendance = repo.allAttendanceFlow.first(),
        existingTasks = repo.allTasksFlow.first(),
        holidays = repo.allHolidaysFlow.first(),
        targetExamId = targetExamId
    )

    if (scheduledTasks.isEmpty()) {
        return ActionCard.ConfirmationCard(
            action = "Revision Plan Up to Date",
            detail = "All remaining ${course.shortName} topics are already scheduled or no free slots are available.",
            icon = "✅"
        )
    }

    scheduledTasks.forEach { repo.insertTask(it) }
    val previewSlots = scheduledTasks.take(3).joinToString(", ") { "${it.dueDate} ${it.dueTime ?: ""}".trim() }
    val suffix = if (scheduledTasks.size > 3) " +${scheduledTasks.size - 3} more" else ""
    return ActionCard.ConfirmationCard(
        action = "Scheduled ${scheduledTasks.size} Study Blocks",
        detail = "${course.shortName}: $previewSlots$suffix"
    )
}

suspend fun ActionExecutor.toggleSyllabusTopic(
    topicHint: String,
    courseHint: String? = null,
    completed: Boolean? = null
): ActionCard.ConfirmationCard {
    val activeSemester = getOrCreateActiveSemester()
    val courses = if (activeSemester != null) repo.getCoursesBySemester(activeSemester.id) else emptyList()
    val targetCourse = courseHint?.takeIf { it.isNotBlank() }?.let { findCourseFuzzy(courses, it) }
    val allTopics = if (targetCourse != null) {
        repo.getSyllabusTopicsForCourse(targetCourse.id)
    } else {
        val activeCourseIds = courses.map { it.id }.toHashSet()
        repo.getAllSyllabusTopics().filter { it.courseId in activeCourseIds }
    }
    val cleanHint = topicHint.trim().lowercase()
    if (cleanHint.isEmpty()) {
        return ActionCard.ConfirmationCard("Topic Not Specified", "Provide a syllabus topic name to toggle.", "ℹ️")
    }
    val match = allTopics.firstOrNull {
        it.topicTitle.lowercase().contains(cleanHint) ||
            cleanHint.contains(it.topicTitle.lowercase()) ||
            it.unitTitle.lowercase().contains(cleanHint)
    } ?: return ActionCard.ConfirmationCard(
        action = "Topic Not Found",
        detail = "Could not find a syllabus topic matching \"$topicHint\".",
        icon = "ℹ️"
    )

    val newState = completed ?: !match.isCompleted
    repo.updateSyllabusTopic(match.copy(isCompleted = newState))
    val stateLabel = if (newState) "Completed" else "Pending"
    return ActionCard.ConfirmationCard(
        action = "Syllabus Updated ✓",
        detail = "\"${match.topicTitle}\" (${match.unitTitle}) marked $stateLabel."
    )
}


suspend fun ActionExecutor.toggleSyllabusTopicById(topicId: String): ActionCard.ConfirmationCard {
    val match = repo.getAllSyllabusTopics().firstOrNull { it.id == topicId }
        ?: return ActionCard.ConfirmationCard("Topic Not Found", "Could not locate syllabus item.", "ℹ️")
    val updated = match.copy(isCompleted = !match.isCompleted)
    repo.updateSyllabusTopic(updated)
    return ActionCard.ConfirmationCard(
        action = if (updated.isCompleted) "Topic Completed ✓" else "Topic Reopened",
        detail = "\"${updated.topicTitle}\" (${updated.unitTitle})"
    )
}

// ── PROACTIVE DAILY BRIEFING & CONTEXTUAL CHIPS ───────────────────────────


suspend fun ActionExecutor.updateCourseSettings(
    courseHint: String?,
    minAttendanceGoal: Int? = null,
    roomHint: String? = null,
    professorHint: String? = null
): ActionCard.ConfirmationCard {
    val activeSemester = getOrCreateActiveSemester()
        ?: return ActionCard.ConfirmationCard("No Active Semester", "Set up an active semester first.", "⚠️")
    val courses = repo.getCoursesBySemester(activeSemester.id)
    val course = courseHint?.takeIf { it.isNotBlank() }?.let { findCourseFuzzy(courses, it) }
        ?: return ActionCard.ConfirmationCard("Course Not Found", "Specify which course to update.", "⚠️")

    val updated = course.copy(
        minAttendanceRequirement = minAttendanceGoal?.coerceIn(50, 100) ?: course.minAttendanceRequirement,
        room = roomHint?.trim()?.takeIf { it.isNotBlank() } ?: course.room,
        professor = professorHint?.trim()?.takeIf { it.isNotBlank() } ?: course.professor
    )
    repo.updateCourse(updated)
    undoStack.push(UndoAction.UpdatedCourse(course))

    val changes = buildList {
        minAttendanceGoal?.let { add("Goal ${it.coerceIn(50, 100)}%") }
        roomHint?.takeIf { it.isNotBlank() }?.let { add("Room $it") }
        professorHint?.takeIf { it.isNotBlank() }?.let { add("Prof. $it") }
    }.ifEmpty { listOf("Settings unchanged") }.joinToString(" · ")

    return ActionCard.ConfirmationCard(
        action = "Updated ${course.shortName} ✓",
        detail = "${course.name}: $changes",
        canUndo = true
    )
}
