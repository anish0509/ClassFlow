package com.anish18.classflow.core.ai

import com.anish18.classflow.core.ai.ActionExecutor.UndoAction
import com.anish18.classflow.core.data.model.Semester
import com.anish18.classflow.core.data.model.isActiveOnDate
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.UUID
import kotlinx.coroutines.flow.first

/**
 * Semester and holiday mutations for Flow AI's ActionExecutor.
 */
suspend fun ActionExecutor.createSemester(
    nameHint: String,
    startDateHint: String? = null,
    endDateHint: String? = null,
    activate: Boolean = true
): ActionCard.ConfirmationCard {
    val cleanName = nameHint.trim().ifBlank { return ActionCard.ConfirmationCard("Missing Name", "Please provide a semester name.", "⚠️") }
    val existing = resolveSemesterByName(cleanName)
    if (existing != null) {
        val previous = repo.getActiveSemester()
        if (activate && previous?.id != existing.id) {
            repo.setActiveSemester(existing.id)
            if (previous != null) {
                undoStack.push(UndoAction.SwitchedSemester(previous.id, previous.name, existing.name))
            }
            return ActionCard.ConfirmationCard(
                action = "Switched to ${existing.name} ✓",
                detail = "'${existing.name}' already exists (${existing.startDate} to ${existing.endDate}), so I switched to it instead of creating a duplicate.",
                icon = "📚",
                canUndo = previous != null
            )
        }
        return ActionCard.ConfirmationCard(
            action = "Semester Already Exists",
            detail = "'${existing.name}' (${existing.startDate} to ${existing.endDate}) is already available${if (existing.isActive) " and active" else ""}.",
            icon = "ℹ️"
        )
    }

    val previousActive = repo.getActiveSemester()
    val today = LocalDate.now()
    val start = startDateHint?.takeIf { it.isNotBlank() }?.let { parseFlexibleDate(it) } ?: today
    val end = endDateHint?.takeIf { it.isNotBlank() }?.let { parseFlexibleDate(it) } ?: start.plusMonths(6)
    val (actualStart, actualEnd) = if (end.isBefore(start)) start to start.plusMonths(6) else start to end

    val newSem = Semester(
        id = UUID.randomUUID().toString(),
        name = cleanName,
        startDate = actualStart.toString(),
        endDate = actualEnd.toString(),
        isActive = false
    )
    repo.insertSemester(newSem)
    if (activate) {
        repo.setActiveSemester(newSem.id)
    }
    undoStack.push(UndoAction.CreatedSemester(newSem.copy(isActive = activate), previousActive?.id))
    return ActionCard.ConfirmationCard(
        action = "Semester Created ✓",
        detail = "'${newSem.name}' (${newSem.startDate} to ${newSem.endDate})${if (activate) " is now your active semester." else " created."}",
        icon = "🎓",
        canUndo = true
    )
}

suspend fun ActionExecutor.switchSemester(nameHint: String): ActionCard.ConfirmationCard {
    val clean = nameHint.trim()
    if (clean.isEmpty()) {
        return ActionCard.ConfirmationCard("Specify Semester", "Which semester would you like to switch to?", "ℹ️")
    }
    val target = resolveSemesterByName(clean)
    if (target == null) {
        val available = getAllSemesters().joinToString(", ") { it.name }.ifBlank { "none" }
        return ActionCard.ConfirmationCard(
            action = "Semester Not Found",
            detail = "Couldn't find \"$clean\". Available semesters: $available.",
            icon = "⚠️"
        )
    }
    val previous = repo.getActiveSemester()
    if (previous?.id == target.id) {
        return ActionCard.ConfirmationCard(
            action = "Already Active",
            detail = "'${target.name}' is already your active semester.",
            icon = "ℹ️"
        )
    }
    repo.setActiveSemester(target.id)
    if (previous != null) {
        undoStack.push(UndoAction.SwitchedSemester(previous.id, previous.name, target.name))
    }
    return ActionCard.ConfirmationCard(
        action = "Switched Semester ✓",
        detail = "Now viewing '${target.name}' (${target.startDate} to ${target.endDate}).",
        icon = "📚",
        canUndo = previous != null
    )
}

suspend fun ActionExecutor.deleteSemester(nameHint: String): ActionCard.ConfirmationCard {
    val target = resolveSemesterByName(nameHint)
        ?: return ActionCard.ConfirmationCard("Semester Not Found", "Couldn't find a semester matching \"$nameHint\".", "⚠️")
    val all = getAllSemesters()
    if (all.size <= 1) {
        return ActionCard.ConfirmationCard(
            action = "Cannot Delete Only Semester",
            detail = "Create another semester before deleting '${target.name}'.",
            icon = "⚠️"
        )
    }
    val replacement = all.firstOrNull { it.id != target.id }
    if (target.isActive && replacement != null) {
        repo.setActiveSemester(replacement.id)
    }
    repo.deleteSemester(target)
    return ActionCard.ConfirmationCard(
        action = "Semester Deleted ✓",
        detail = "Deleted '${target.name}'${if (target.isActive && replacement != null) " and switched to '${replacement.name}'." else "."}",
        icon = "🗑️"
    )
}

suspend fun ActionExecutor.addHoliday(dateHint: String, reason: String?): ActionCard.ConfirmationCard {
    val normalizedDate = parseFlexibleDate(dateHint)?.toString() ?: dateHint
    val r = reason?.ifBlank { null } ?: "Holiday"
    val holiday = repo.addHoliday(normalizedDate, r, isAcademic = true)
    undoStack.push(
        UndoAction.DeclaredHolidayRange(
            holidays = listOf(holiday),
            description = "$r ($normalizedDate)"
        )
    )
    return ActionCard.ConfirmationCard("Holiday Added ✓", "$r on $normalizedDate", "✅", canUndo = true)
}

suspend fun ActionExecutor.declareHolidayRange(
    startDateHint: String,
    endDateHint: String,
    reason: String?
): ActionCard.HolidayRangeCard {
    val today = LocalDate.now()
    val start = parseFlexibleDate(startDateHint) ?: today
    val end = parseFlexibleDate(endDateHint) ?: start

    val actualStart = if (start.isAfter(end)) end else start
    val requestedEnd = if (start.isAfter(end)) start else end
    // Cap holiday ranges to 60 days to prevent accidental/injected multi-year loops.
    val maxEnd = actualStart.plusDays(59)
    val actualEnd = if (requestedEnd.isAfter(maxEnd)) maxEnd else requestedEnd

    val activeSem = getOrCreateActiveSemester()
    val allSessions = if (activeSem != null) repo.getClassesBySemester(activeSem.id) else emptyList()

    val holidayList = mutableListOf<com.anish18.classflow.core.data.model.Holiday>()
    var mutedCount = 0

    var cursor = actualStart
    while (!cursor.isAfter(actualEnd)) {
        val cursorStr = cursor.toString()
        val daySessions = allSessions.filter { it.isActiveOnDate(cursor) }
        mutedCount += daySessions.size

        holidayList.add(
            com.anish18.classflow.core.data.model.Holiday(
                id = UUID.randomUUID().toString(),
                date = cursorStr,
                reason = reason?.ifBlank { null } ?: "Academic Holiday",
                isAcademic = true
            )
        )
        cursor = cursor.plusDays(1)
    }

    repo.addHolidays(holidayList)

    undoStack.push(
        UndoAction.DeclaredHolidayRange(
            holidays = holidayList,
            description = "${reason ?: "Holiday"} ($actualStart to $actualEnd)"
        )
    )

    val daysCount = ChronoUnit.DAYS.between(actualStart, actualEnd).toInt() + 1
    val dateRangeStr = if (actualStart == actualEnd) actualStart.toString() else "$actualStart to $actualEnd"

    return ActionCard.HolidayRangeCard(
        reason = reason?.ifBlank { null } ?: "Academic Holiday",
        dateRange = dateRangeStr,
        daysCount = daysCount,
        mutedClassesCount = mutedCount
    )
}

suspend fun ActionExecutor.removeHoliday(dateHint: String?, reasonHint: String? = null): ActionCard.ConfirmationCard {
    val all = repo.allHolidaysFlow.first()
    val targetDate = dateHint?.trim()?.takeIf { it.isNotBlank() }?.let { parseFlexibleDate(it)?.toString() ?: it }
    val matches = all.filter { h ->
        (targetDate != null && h.date == targetDate) ||
            (!reasonHint.isNullOrBlank() && h.reason.contains(reasonHint, ignoreCase = true))
    }.ifEmpty {
        if (targetDate == null && reasonHint.isNullOrBlank()) emptyList() else emptyList()
    }
    if (matches.isEmpty()) {
        return ActionCard.ConfirmationCard("Holiday Not Found", "No matching holiday found to remove.", "ℹ️")
    }
    matches.forEach { repo.removeHoliday(it) }
    undoStack.push(UndoAction.RemovedHolidays(matches, matches.first().reason))
    return ActionCard.ConfirmationCard(
        action = "Holiday Removed ✓",
        detail = "Removed ${matches.size} holiday entry(s): ${matches.joinToString { "${it.reason} (${it.date})" }}",
        icon = "🗑️",
        canUndo = true
    )
}


suspend fun ActionExecutor.removeHolidayById(holidayId: String): ActionCard.ConfirmationCard {
    val match = repo.allHolidaysFlow.first().firstOrNull { it.id == holidayId }
        ?: return ActionCard.ConfirmationCard("Already Removed", "Holiday entry not found.", "ℹ️")
    repo.removeHoliday(match)
    undoStack.push(UndoAction.RemovedHolidays(listOf(match), "${match.reason} (${match.date})"))
    return ActionCard.ConfirmationCard(
        action = "Holiday Removed ✓",
        detail = "${match.reason} on ${match.date}",
        icon = "🗑️",
        canUndo = true
    )
}
