package com.anish18.classflow.core.ai

import com.anish18.classflow.core.ai.ActionExecutor.UndoAction
import com.anish18.classflow.core.data.model.Exam
import com.anish18.classflow.core.data.model.Task
import java.time.LocalDate
import java.util.UUID
import javax.inject.Singleton
import kotlinx.coroutines.flow.first

/**
 * Task and exam mutations for Flow AI's ActionExecutor.
 */
@Singleton
suspend fun ActionExecutor.addTask(
    title: String,
    courseHint: String?,
    dueDateHint: String?,
    priority: String
): ActionCard.ConfirmationCard {
    val activeSemester = getOrCreateActiveSemester()
    val courses = if (activeSemester != null) repo.getCoursesBySemester(activeSemester.id) else emptyList()

    val course = courseHint?.let { hint ->
        findCourseFuzzy(courses, hint)
    }
    val normalizedDueDate = dueDateHint?.trim()?.takeIf { it.isNotBlank() }?.let { raw ->
        parseFlexibleDate(raw)?.toString() ?: raw
    } ?: LocalDate.now().toString()

    val task = Task(
        id = UUID.randomUUID().toString(),
        courseId = course?.id,
        title = title,
        description = null,
        dueDate = normalizedDueDate,
        priority = priority,
        status = "pending",
        createdAt = java.time.Instant.now().toString()
    )
    repo.insertTask(task)
    undoStack.push(UndoAction.AddedTask(task))

    return ActionCard.ConfirmationCard(
        action = "Task Added ✓",
        detail = "\"$title\"" +
            (if (course != null) " for ${course.name}" else "") +
            " · Due $normalizedDueDate" +
            " · ${priority.replaceFirstChar { it.uppercase() }} priority",
        canUndo = true
    )
}


suspend fun ActionExecutor.markTaskDone(titleHint: String): ActionCard.ConfirmationCard {
    val cleanHint = titleHint.trim()
    if (cleanHint.isEmpty()) {
        return ActionCard.ConfirmationCard("Specify Task", "Tell me which task name to mark as completed.", "ℹ️")
    }
    val activeSemester = getOrCreateActiveSemester()
    val activeCourseIds = if (activeSemester != null) {
        repo.getCoursesBySemester(activeSemester.id).map { it.id }.toHashSet()
    } else emptySet()
    val pending = repo.getPendingTasks().filter { it.courseId == null || it.courseId in activeCourseIds }
    val match = pending.firstOrNull {
        it.title.contains(cleanHint, ignoreCase = true) ||
            cleanHint.contains(it.title, ignoreCase = true)
    }

    if (match == null) {
        return ActionCard.ConfirmationCard("Task Not Found", "No pending task matching \"$cleanHint\" found.", "ℹ️")
    }

    val completed = match.copy(
        status = "completed",
        completedAt = java.time.Instant.now().toString()
    )
    repo.updateTask(completed)
    undoStack.push(UndoAction.CompletedTask(match))
    return ActionCard.ConfirmationCard(
        action = "Task Completed ✓",
        detail = "\"${match.title}\" marked as done.",
        canUndo = true
    )
}


suspend fun ActionExecutor.markTaskDoneById(taskId: String): ActionCard.ConfirmationCard {
    val match = repo.getPendingTasks().firstOrNull { it.id == taskId }
        ?: return ActionCard.ConfirmationCard("Already Completed", "Task was already updated.", "✅")
    val completed = match.copy(
        status = "completed",
        completedAt = java.time.Instant.now().toString()
    )
    repo.updateTask(completed)
    undoStack.push(UndoAction.CompletedTask(match))
    return ActionCard.ConfirmationCard(
        action = "Task Completed ✓",
        detail = "\"${match.title}\" marked as done.",
        canUndo = true
    )
}

suspend fun ActionExecutor.addExam(
    titleHint: String,
    courseHint: String?,
    dateHint: String?,
    timeHint: String?,
    examType: String,
    location: String?
): ActionCard.ConfirmationCard {
    val activeSemester = getOrCreateActiveSemester()
        ?: return ActionCard.ConfirmationCard("No Active Semester", "Please set up a semester first.")

    val courses = repo.getCoursesBySemester(activeSemester.id)
    val course = courseHint?.let { findCourseFuzzy(courses, it) }

    val dateStr = dateHint?.trim()?.takeIf { it.isNotBlank() }?.let { raw ->
        parseFlexibleDate(raw)?.toString() ?: raw
    } ?: LocalDate.now().plusWeeks(1).toString()
    val timeStr = timeHint ?: "09:00 AM"

    val exam = Exam(
        id = 0,
        title = titleHint.ifBlank { "${course?.name ?: "Course"} Exam" },
        examType = examType,
        courseId = course?.id,
        examDate = dateStr,
        examTime = timeStr,
        location = location ?: course?.room ?: "Hall TBA",
        semesterId = activeSemester.id,
        isCompleted = false
    )
    examRepo.addExam(exam)

    return ActionCard.ConfirmationCard(
        action = "Exam Scheduled ✓",
        detail = "${exam.title} (${exam.examType})" +
            (course?.let { " for ${it.name}" } ?: "") +
            " · $dateStr at $timeStr" +
            (exam.location?.let { " in $it" } ?: "")
    )
}

suspend fun ActionExecutor.deleteTask(titleHint: String): ActionCard.ConfirmationCard {
    val cleanHint = titleHint.trim()
    if (cleanHint.isEmpty()) {
        return ActionCard.ConfirmationCard("Specify Task", "Tell me which task name to delete.", "ℹ️")
    }
    val activeSem = getOrCreateActiveSemester()
    val activeCourseIds = if (activeSem != null) {
        repo.getCoursesBySemester(activeSem.id).map { it.id }.toHashSet()
    } else emptySet()
    val allTasks = repo.allTasksFlow.first().filter { it.courseId == null || it.courseId in activeCourseIds }
    val match = allTasks.firstOrNull {
        it.title.contains(cleanHint, ignoreCase = true) || cleanHint.contains(it.title, ignoreCase = true)
    } ?: return ActionCard.ConfirmationCard("Task Not Found", "No task matching \"$cleanHint\" found.", "ℹ️")
    repo.deleteTask(match)
    undoStack.push(UndoAction.DeletedTask(match))
    return ActionCard.ConfirmationCard(
        action = "Task Deleted ✓",
        detail = "Deleted \"${match.title}\".",
        icon = "🗑️",
        canUndo = true
    )
}


suspend fun ActionExecutor.markExamDone(titleHint: String): ActionCard.ConfirmationCard {
    val cleanHint = titleHint.trim()
    if (cleanHint.isEmpty()) {
        return ActionCard.ConfirmationCard("Specify Exam", "Tell me which exam title to mark completed.", "ℹ️")
    }
    val activeSem = getOrCreateActiveSemester()
    val exams = if (activeSem != null) examRepo.getExamsBySemester(activeSem.id) else emptyList()
    val match = exams.filter { !it.isCompleted }.firstOrNull {
        it.title.contains(cleanHint, ignoreCase = true) || cleanHint.contains(it.title, ignoreCase = true)
    } ?: return ActionCard.ConfirmationCard("Exam Not Found", "No upcoming exam matching \"$cleanHint\" found.", "ℹ️")
    examRepo.updateExam(match.copy(isCompleted = true))
    undoStack.push(UndoAction.UpdatedExam(match))
    return ActionCard.ConfirmationCard(
        action = "Exam Completed ✓",
        detail = "Marked \"${match.title}\" as completed.",
        canUndo = true
    )
}


suspend fun ActionExecutor.markExamDoneById(examId: Long): ActionCard.ConfirmationCard {
    val match = examRepo.getExamById(examId)
        ?: return ActionCard.ConfirmationCard("Exam Not Found", "Could not locate exam.", "ℹ️")
    examRepo.updateExam(match.copy(isCompleted = true))
    undoStack.push(UndoAction.UpdatedExam(match))
    return ActionCard.ConfirmationCard(
        action = "Exam Completed ✓",
        detail = "Marked \"${match.title}\" as completed.",
        canUndo = true
    )
}


suspend fun ActionExecutor.deleteExam(titleHint: String): ActionCard.ConfirmationCard {
    val cleanHint = titleHint.trim()
    if (cleanHint.isEmpty()) {
        return ActionCard.ConfirmationCard("Specify Exam", "Tell me which exam title to delete.", "ℹ️")
    }
    val activeSem = getOrCreateActiveSemester()
    val exams = if (activeSem != null) examRepo.getExamsBySemester(activeSem.id) else emptyList()
    val match = exams.firstOrNull {
        it.title.contains(cleanHint, ignoreCase = true) || cleanHint.contains(it.title, ignoreCase = true)
    } ?: return ActionCard.ConfirmationCard("Exam Not Found", "No exam matching \"$cleanHint\" found.", "ℹ️")
    examRepo.deleteExam(match)
    undoStack.push(UndoAction.DeletedExam(match))
    return ActionCard.ConfirmationCard(
        action = "Exam Deleted ✓",
        detail = "Deleted \"${match.title}\" (${match.examDate}).",
        icon = "🗑️",
        canUndo = true
    )
}
