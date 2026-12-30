package com.anish18.classflow.features.schedule

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.zIndex
import com.anish18.classflow.core.data.model.Attendance
import com.anish18.classflow.core.data.model.ClassSession
import com.anish18.classflow.core.data.model.Course
import com.anish18.classflow.core.data.model.Exam
import com.anish18.classflow.core.data.model.Holiday
import com.anish18.classflow.core.data.model.Task
import com.anish18.classflow.core.designsystem.components.AttendanceDialog
import com.anish18.classflow.core.designsystem.components.LiquidDeleteConfirmationDialog
import com.anish18.classflow.core.designsystem.components.LocalBackdrop
import com.anish18.classflow.core.designsystem.components.LocalLiquidGlassBackdrop
import com.anish18.classflow.core.designsystem.components.ShiftClassLiquidDialog
import com.anish18.classflow.core.designsystem.components.TaskActionDialog
import com.anish18.classflow.core.designsystem.glass.agsl.LiquidGlassBackdrop
import com.anish18.classflow.core.designsystem.glass.engine.Backdrop
import com.anish18.classflow.features.deadlines.AddTaskLiquidDialog
import com.anish18.classflow.features.deadlines.ExamDetailsLiquidDialog
import com.anish18.classflow.features.holidays.AddHolidayLiquidDialog
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
internal fun ScheduleDialogsHost(
    viewModel: ScheduleViewModel,
    combinedBackdrop: Backdrop,
    combinedLiquidBackdrop: LiquidGlassBackdrop,
    courses: List<Course>,
    classes: List<ClassSession>,
    attendance: List<Attendance>,
    holidays: List<Holiday>,
    selectedClassForMenu: Pair<ClassSession, String>?,
    selectedBlockBounds: Rect?,
    selectedBlockShowAnchorSeed: Boolean,
    activeBlockKey: String?,
    showAttendanceMenu: Boolean,
    onAttendanceMenuDismiss: () -> Unit,
    onOriginVisibilityChanged: (Boolean) -> Unit,
    onAttendanceDismissFinished: () -> Unit,
    onRequestDeleteClass: (ClassSession) -> Unit,
    selectedClassForShift: Pair<ClassSession, LocalDate>?,
    showShiftModal: Boolean,
    onRequestShift: (ClassSession, LocalDate) -> Unit,
    onShiftModalDismiss: () -> Unit,
    selectedExamForDetail: Exam?,
    onExamDetailDismiss: () -> Unit,
    onRequestDeleteExam: (Exam) -> Unit,
    selectedTaskForMenu: Task?,
    selectedTaskBounds: Rect?,
    showTaskMenu: Boolean,
    onTaskMenuDismiss: () -> Unit,
    onTaskMenuDismissFinished: () -> Unit,
    onRequestEditTask: (Task) -> Unit,
    onRequestDeleteTask: (Task) -> Unit,
    taskToEdit: Task?,
    showEditTaskDialog: Boolean,
    onEditTaskDismiss: () -> Unit,
    holidayToEdit: Holiday?,
    showHolidayDialog: Boolean,
    onHolidayDialogDismiss: () -> Unit,
    pendingDeleteClass: ClassSession?,
    onPendingDeleteClassChange: (ClassSession?) -> Unit,
    pendingDeleteExam: Exam?,
    onPendingDeleteExamChange: (Exam?) -> Unit,
    pendingDeleteTask: Task?,
    onPendingDeleteTaskChange: (Task?) -> Unit,
    pendingDeleteHoliday: Holiday?,
    onPendingDeleteHolidayChange: (Holiday?) -> Unit,
    onCourseClick: (String) -> Unit
) {
    CompositionLocalProvider(
        LocalBackdrop provides combinedBackdrop,
        LocalLiquidGlassBackdrop provides combinedLiquidBackdrop
    ) {
    // ---------------------------------------------------------------------------
    // iOS Morphing Attendance Context Menu + Shift Class Sheet
    // ---------------------------------------------------------------------------
    val menuPair = selectedClassForMenu
    val menuSession = menuPair?.first
    val menuDateStr = menuPair?.second ?: LocalDate.now().toString()
    val menuDate = remember(menuDateStr) {
        try { LocalDate.parse(menuDateStr) } catch (_: Exception) { LocalDate.now() }
    }
    val menuAttendanceRecord = remember(attendance, menuSession?.id, menuDateStr) {
        if (menuSession != null) attendance.find { it.classId == menuSession.id && it.date == menuDateStr } else null
    }
    val menuShiftedInRecord = remember(attendance, menuSession?.id, menuDateStr) {
        if (menuSession != null) attendance.find { it.classId == menuSession.id && it.shiftedToDate == menuDateStr && it.status == "shifted" } else null
    }
    val menuCourse = remember(courses, menuSession?.courseId) {
        courses.find { it.id == menuSession?.courseId }
    }
    val menuSessionTime = menuSession?.let { "${it.startTime.take(5)}–${it.endTime.take(5)}" } ?: ""

    androidx.compose.runtime.key(activeBlockKey) {
        AttendanceDialog(
            currentStatus = menuAttendanceRecord?.status,
            isFuture = menuDate.isAfter(LocalDate.now()),
            visible = showAttendanceMenu && menuSession != null,
            anchorBounds = selectedBlockBounds,
            courseName = menuCourse?.shortName?.ifBlank { menuCourse.name } ?: menuCourse?.name,
            courseColorHex = menuCourse?.color,
            sessionTime = menuSessionTime,
            sessionRoom = menuSession?.room,
            isExtraClass = menuSession != null && (menuSession.isExtra || menuSession.repeatMode == "once"),
            isShiftedIn = menuShiftedInRecord != null,
            showAnchorContent = selectedBlockShowAnchorSeed,
            onDeleteExtraClass = {
                onAttendanceMenuDismiss()
                if (menuSession != null) onRequestDeleteClass(menuSession)
            },
            backdrop = combinedBackdrop,
            modifier = Modifier.zIndex(9999f),
            onDismissRequest = {
                onAttendanceMenuDismiss()
            },
            onOriginVisibilityChanged = { hidden ->
                onOriginVisibilityChanged(hidden)
            },
            onDismissFinished = {
                onAttendanceDismissFinished()
            },
            onMarkAttendance = { status ->
                if (menuSession != null) {
                    viewModel.markAttendance(menuSession, menuDateStr, status)
                    onAttendanceMenuDismiss()
                }
            },
            onClearAttendance = {
                if (menuSession != null) {
                    viewModel.removeAttendance(menuSession.id, menuDateStr)
                    onAttendanceMenuDismiss()
                }
            },
            onShiftClick = {
                if (menuSession != null) {
                    onRequestShift(menuSession, menuDate)
                    onAttendanceMenuDismiss()
                }
            },
            onRestoreShift = {
                if (menuSession != null) {
                    viewModel.restoreShiftClassSession(menuSession, menuDate)
                    onAttendanceMenuDismiss()
                }
            },
            onCourseDetailsClick = {
                val cId = menuSession?.courseId
                onAttendanceMenuDismiss()
                if (!cId.isNullOrBlank()) {
                    onCourseClick(cId)
                }
            }
        )
    }

    val shiftPair = selectedClassForShift
    val shiftSession = shiftPair?.first
    val shiftOriginalDate = shiftPair?.second ?: LocalDate.now()
    val shiftCourse = remember(courses, shiftSession?.courseId) {
        courses.find { it.id == shiftSession?.courseId }
    }
    val isShiftSessionAlreadyShifted = remember(attendance, shiftSession?.id, shiftOriginalDate) {
        shiftSession != null && attendance.any {
            it.classId == shiftSession.id &&
                it.status == "shifted" &&
                (it.date == shiftOriginalDate.toString() || it.shiftedToDate == shiftOriginalDate.toString())
        }
    }
    ShiftClassLiquidDialog(
        visible = showShiftModal && shiftSession != null,
        classSession = shiftSession,
        course = shiftCourse,
        initialDate = shiftOriginalDate,
        existingClasses = classes,
        courses = courses,
        isAlreadyShifted = isShiftSessionAlreadyShifted,
        onRestoreOriginal = {
            if (shiftSession != null) {
                viewModel.restoreShiftClassSession(shiftSession, shiftOriginalDate)
            }
        },
        onDismissRequest = onShiftModalDismiss,
        onConfirmShift = { newDate, start, end, room ->
            if (shiftSession != null) {
                viewModel.shiftClassSession(shiftSession, shiftOriginalDate, newDate, start, end, room)
            }
        }
    )

    // ---------------------------------------------------------------------------
    // Exam Details Glass Dialog
    // ---------------------------------------------------------------------------
    selectedExamForDetail?.let { activeExam ->
        ExamDetailsLiquidDialog(
            exam = activeExam,
            courses = courses,
            onDismissRequest = onExamDetailDismiss,
            onToggleCompleted = { viewModel.toggleExamCompleted(activeExam) },
            onDelete = {
                onExamDetailDismiss()
                    onRequestDeleteExam(activeExam)
            }
        )
    }
    val activeTask = selectedTaskForMenu
    val activeTaskCourse = remember(courses, activeTask?.courseId) {
        courses.find { it.id == activeTask?.courseId }
    }
    val activeTaskIsOverdue = remember(activeTask) {
        if (activeTask == null || activeTask.status.equals("completed", ignoreCase = true)) {
            false
        } else {
            val due = activeTask.dueDate?.trim()
            if (due.isNullOrBlank()) false
            else runCatching { LocalDate.parse(due).isBefore(LocalDate.now()) }.getOrDefault(false)
        }
    }
    val activeTaskHeader = remember(activeTask) {
        activeTask?.let { task ->
            val timePart = task.dueTime?.takeIf { it.isNotBlank() }?.take(5) ?: "All Day"
            val datePart = task.dueDate?.takeIf { it.isNotBlank() }?.let { raw ->
                runCatching {
                    LocalDate.parse(raw).format(DateTimeFormatter.ofPattern("d MMM", Locale.US))
                }.getOrDefault(raw)
            }
            listOfNotNull(task.title, datePart, timePart).joinToString(" • ")
        }
    }
    androidx.compose.runtime.key(activeTask?.id) {
        TaskActionDialog(
            visible = showTaskMenu && activeTask != null,
            isCompleted = activeTask?.status.equals("completed", ignoreCase = true),
            isOverdue = activeTaskIsOverdue,
            courseColorHex = activeTaskCourse?.color,
            headerLabel = activeTaskHeader,
            showAnchorContent = false,
            anchorBounds = selectedTaskBounds,
            backdrop = combinedBackdrop,
            modifier = Modifier.zIndex(9999f),
            onDismissRequest = {
                onTaskMenuDismiss()
            },
            onDismissFinished = {
                onTaskMenuDismissFinished()
            },
            onToggleComplete = {
                activeTask?.let { viewModel.toggleTaskStatus(it) }
                onTaskMenuDismiss()
            },
            onEdit = {
                onTaskMenuDismiss()
                if (activeTask != null) {
                    onRequestEditTask(activeTask)
                }
            },
            onOpenCourse = activeTask?.courseId?.let { courseId ->
                {
                    onTaskMenuDismiss()
                    onCourseClick(courseId)
                }
            },
            onDelete = {
                onTaskMenuDismiss()
                if (activeTask != null) onRequestDeleteTask(activeTask)
            }
        )
    }

    if (showEditTaskDialog && taskToEdit != null) {
        AddTaskLiquidDialog(
            visible = showEditTaskDialog,
            courses = courses,
            taskToEdit = taskToEdit,
            backdrop = combinedBackdrop,
            onDismissRequest = {
                onEditTaskDismiss()
            },
            onAddTask = { _, _, _, _, _ -> },
            onUpdateTask = { task, title, desc, courseId, dueDate, dueTime ->
                viewModel.updateTask(task, title, desc, courseId, dueDate, dueTime)
                onEditTaskDismiss()
            },
            onUpdateTaskWithPriority = { task, title, desc, courseId, dueDate, dueTime, priority ->
                viewModel.updateTask(task, title, desc, courseId, dueDate, dueTime, priority)
                onEditTaskDismiss()
            }
        )
    }

    if (showHolidayDialog) {
        AddHolidayLiquidDialog(
            visible = true,
            holidays = holidays,
            initialHoliday = holidayToEdit,
            onDismissRequest = {
                onHolidayDialogDismiss()
            },
            onAddHoliday = { date, reason, isAcademic ->
                viewModel.addHoliday(date, reason, isAcademic)
                onHolidayDialogDismiss()
            },
            onUpdateHoliday = { holiday ->
                viewModel.updateHoliday(holiday)
                onHolidayDialogDismiss()
            },
            onRemoveHoliday = { holiday ->
                viewModel.removeHoliday(holiday)
                if (holidayToEdit?.id == holiday.id) {
                    onHolidayDialogDismiss()
                }
            },
            backdrop = combinedBackdrop
        )
    }

    pendingDeleteClass?.let { target ->
        LiquidDeleteConfirmationDialog(
            title = "Delete Extra Class?",
            message = "Remove this extra class session from your timetable?",
            onConfirm = { viewModel.deleteClassSession(target) },
            onDismiss = { onPendingDeleteClassChange(null) }
        )
    }

    pendingDeleteExam?.let { target ->
        LiquidDeleteConfirmationDialog(
            title = "Delete Exam?",
            message = "Are you sure you want to delete \"${target.title}\"? This action cannot be undone.",
            onConfirm = { viewModel.deleteExam(target) },
            onDismiss = { onPendingDeleteExamChange(null) }
        )
    }

    pendingDeleteTask?.let { target ->
        LiquidDeleteConfirmationDialog(
            title = "Delete Task?",
            message = "Are you sure you want to delete \"${target.title}\"? This action cannot be undone.",
            onConfirm = { viewModel.deleteTask(target) },
            onDismiss = { onPendingDeleteTaskChange(null) }
        )
    }

    pendingDeleteHoliday?.let { target ->
        LiquidDeleteConfirmationDialog(
            title = "Delete Holiday?",
            message = "Remove \"${target.reason}\" from your calendar?",
            onConfirm = { viewModel.removeHoliday(target) },
            onDismiss = { onPendingDeleteHolidayChange(null) }
        )
    }
    }
}
