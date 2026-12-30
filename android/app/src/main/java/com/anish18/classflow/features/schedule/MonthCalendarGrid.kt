package com.anish18.classflow.features.schedule

import androidx.compose.foundation.background
import androidx.core.graphics.toColorInt
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anish18.classflow.core.data.model.Attendance
import com.anish18.classflow.core.data.model.ClassSession
import com.anish18.classflow.core.data.model.Course
import com.anish18.classflow.core.data.model.Exam
import com.anish18.classflow.core.data.model.Holiday
import com.anish18.classflow.core.data.model.Semester
import com.anish18.classflow.core.data.model.Task
import com.anish18.classflow.core.data.model.isActiveOnDate
import com.anish18.classflow.core.designsystem.theme.*
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale

/**
 * Authentic Stacked Month View Grid.
 * Displays a 7-column weekday layout (Sun - Sat) with a dynamic 5 or 6 row month grid.
 * - Highlights current day with a cyan pill badge matching Google Calendar optics
 * - Miniature colored course event pills with ellipsis
 * - Holiday, task, and exam indicators
 * - Tapping a day switches to 1-day view; tapping a class opens attendance dialog
 */
@Composable
fun MonthCalendarGrid(
    yearMonth: YearMonth,
    courses: List<Course>,
    classes: List<ClassSession>,
    attendance: List<Attendance>,
    holidays: List<Holiday>,
    tasks: List<Task>,
    activeSemester: Semester?,
    showTasksOnTimetable: Boolean,
    onDateClick: (LocalDate) -> Unit,
    onClassClick: (ClassSession, String, Rect) -> Unit,
    onTaskClick: (Task, Rect) -> Unit,
    modifier: Modifier = Modifier,
    exams: List<Exam> = emptyList(),
    onExamClick: (Exam) -> Unit = {}
) {
    val isDark = ThemeState.isDark
    val today = remember { LocalDate.now() }
    val daysOfWeek = remember { listOf("SUN", "MON", "TUE", "WED", "THU", "FRI", "SAT") }
    val todayDayOfWeekIndex = remember(today) { today.dayOfWeek.value % 7 }

    // First day of month and grid bounds calculation
    val firstDayOfMonth = remember(yearMonth) { yearMonth.atDay(1) }
    val firstDayOfWeek = firstDayOfMonth.dayOfWeek
    val startOffset = firstDayOfWeek.value % 7 // 0 for Sun, 1 for Mon, etc.
    val gridStartDate = remember(firstDayOfMonth, startOffset) {
        firstDayOfMonth.minusDays(startOffset.toLong())
    }
    val daysInMonth = yearMonth.lengthOfMonth()
    val totalDaysNeeded = startOffset + daysInMonth
    val numRows = if (totalDaysNeeded > 35) 6 else 5
    val totalCells = numRows * 7
    val calendarDates = remember(gridStartDate, totalCells) {
        (0 until totalCells).map { gridStartDate.plusDays(it.toLong()) }
    }

    val gridBorderColor = if (isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.09f)

    Column(
        modifier = modifier.fillMaxSize()
    ) {
        // 1. Day of Week Headers Row (SUN - SAT)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(28.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            daysOfWeek.forEachIndexed { index, dayName ->
                val isTodayColumn = index == todayDayOfWeekIndex
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = dayName,
                        color = if (isTodayColumn) TextPrimary else TextSecondary.copy(alpha = 0.75f),
                        fontSize = 11.sp,
                        fontWeight = if (isTodayColumn) FontWeight.Bold else FontWeight.SemiBold,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        // Top divider line below weekday headers
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(0.5.dp)
                .background(gridBorderColor)
        )

        // 2. Month Grid of Days
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            val cellHeight = maxHeight / numRows
            val cellWidth = maxWidth / 7

            Column(modifier = Modifier.fillMaxSize()) {
                (0 until numRows).forEach { rowIndex ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(cellHeight)
                    ) {
                        (0..6).forEach { colIndex ->
                            val cellIndex = rowIndex * 7 + colIndex
                            val date = calendarDates[cellIndex]
                            val isToday = date.isEqual(today)
                            val isCurrentMonth = date.month == yearMonth.month

                            MonthDayCell(
                                date = date,
                                isToday = isToday,
                                isCurrentMonth = isCurrentMonth,
                                courses = courses,
                                classes = classes,
                                attendance = attendance,
                                holidays = holidays,
                                tasks = tasks,
                                exams = exams,
                                activeSemester = activeSemester,
                                showTasksOnTimetable = showTasksOnTimetable,
                                cellWidth = cellWidth,
                                cellHeight = cellHeight,
                                borderColor = gridBorderColor,
                                isLastColumn = colIndex == 6,
                                isLastRow = rowIndex == numRows - 1,
                                onDateClick = { onDateClick(date) },
                                onClassClick = onClassClick,
                                onTaskClick = onTaskClick,
                                onExamClick = onExamClick
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthDayCell(
    date: LocalDate,
    isToday: Boolean,
    isCurrentMonth: Boolean,
    courses: List<Course>,
    classes: List<ClassSession>,
    attendance: List<Attendance>,
    holidays: List<Holiday>,
    tasks: List<Task>,
    exams: List<Exam>,
    activeSemester: Semester?,
    showTasksOnTimetable: Boolean,
    cellWidth: Dp,
    cellHeight: Dp,
    borderColor: Color,
    isLastColumn: Boolean,
    isLastRow: Boolean,
    onDateClick: () -> Unit,
    onClassClick: (ClassSession, String, Rect) -> Unit,
    onTaskClick: (Task, Rect) -> Unit,
    onExamClick: (Exam) -> Unit
) {
    val isDark = ThemeState.isDark
    val dateStr = remember(date) { date.toString() }

    // Compute classes for this date
    val dayClasses = remember(date, classes, attendance, activeSemester) {
        computeClassesForDate(date, classes, attendance, activeSemester)
    }

    // Compute holidays for this date
    val dayHolidays = remember(dateStr, holidays) {
        holidays.filter { it.date == dateStr }
    }
    val isAcademicHoliday = remember(dayHolidays) {
        dayHolidays.any { it.isAcademic }
    }

    // Compute tasks for this date
    val dayTasks = remember(dateStr, tasks, showTasksOnTimetable) {
        if (showTasksOnTimetable) {
            tasks.filter { it.dueDate == dateStr && !it.status.equals("completed", ignoreCase = true) }
        } else emptyList()
    }

    // Compute exams for this date
    val dayExams = remember(dateStr, exams) {
        exams.filter { it.examDate == dateStr && !it.isCompleted }
    }

    val allEvents = remember(dayHolidays, dayClasses, dayExams, dayTasks) {
        buildList<Triple<Int, Int, MonthDayEvent>> {
            dayHolidays.forEach { add(Triple(0, 0, MonthDayEvent.HolidayEvent(it))) }
            dayExams.forEach { add(Triple(timeStringToMinutes(it.examTime), 1, MonthDayEvent.ExamEvent(it))) }
            dayClasses.forEach { add(Triple(timeStringToMinutes(it.startTime), 2, MonthDayEvent.ClassEvent(it))) }
            dayTasks.forEach { task ->
                val mins = if (task.dueTime.isNullOrBlank()) Int.MAX_VALUE else timeStringToMinutes(task.dueTime)
                add(Triple(mins, 3, MonthDayEvent.TaskEvent(task)))
            }
        }
            .sortedWith(compareBy<Triple<Int, Int, MonthDayEvent>>({ it.first }, { it.second }))
            .map { it.third }
    }

    val totalItems = allEvents.size
    val availableHeight = (cellHeight - 26.dp).coerceAtLeast(0.dp)
    val maxWithoutMore = (availableHeight.value / 17.5f).toInt().coerceAtLeast(1)
    val maxWithMore = ((availableHeight.value - 13f) / 17.5f).toInt().coerceAtLeast(1)

    val allowRenderItems = if (totalItems <= maxWithoutMore) {
        totalItems
    } else {
        maxWithMore
    }

    val itemsToDisplay = allEvents.take(allowRenderItems)
    val remainingCount = totalItems - allowRenderItems

    Box(
        modifier = Modifier
            .width(cellWidth)
            .height(cellHeight)
            .background(
                if (isToday) (if (isDark) Color.White.copy(alpha = 0.09f) else Color.Black.copy(alpha = 0.06f))
                else Color.Transparent
            )
            .clickable(onClick = onDateClick)
    ) {
        // Vertical divider (right border)
        if (!isLastColumn) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .width(0.5.dp)
                    .fillMaxHeight()
                    .background(borderColor)
            )
        }

        // Horizontal divider (bottom border)
        if (!isLastRow) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .height(0.5.dp)
                    .fillMaxWidth()
                    .background(borderColor)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 1.5.dp, vertical = 2.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Day Number Badge matching iOS CFTheme.todayBadgeFill
            Box(
                modifier = Modifier
                    .padding(top = 1.dp, bottom = 2.dp)
                    .defaultMinSize(minWidth = 22.dp, minHeight = 19.dp)
                    .clip(CircleShape)
                    .background(
                        if (isToday) (if (isDark) Color.White else WaterBlue)
                        else Color.Transparent
                    )
                    .padding(horizontal = 5.dp, vertical = 2.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = date.dayOfMonth.toString(),
                    color = when {
                        isToday -> if (isDark) Color.Black else Color.White
                        isCurrentMonth -> TextPrimary
                        else -> TextSecondary
                    },
                    fontSize = 11.5.sp,
                    fontWeight = if (isToday) FontWeight.Bold else if (isCurrentMonth) FontWeight.Medium else FontWeight.Normal,
                    lineHeight = 12.sp
                )
            }

            // Events Chips List
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.5.dp)
            ) {
                itemsToDisplay.forEach { event ->
                    when (event) {
                        is MonthDayEvent.HolidayEvent -> {
                            val holiday = event.holiday
                            val bg = if (holiday.isAcademic) NeonOrange else NeonGreen
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(15.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(bg.copy(alpha = 0.30f))
                                    .padding(horizontal = 3.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                Text(
                                    text = holiday.reason,
                                    color = TextPrimary,
                                    fontSize = 8.5.sp,
                                    letterSpacing = (-0.2).sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        is MonthDayEvent.ClassEvent -> {
                            val session = event.session
                            val associatedCourse = courses.find { it.id == session.courseId }
                            val courseColor = remember(associatedCourse) {
                                try {
                                    associatedCourse?.color?.let { Color(it.toColorInt()) } ?: WaterBlue
                                } catch (_: Exception) {
                                    WaterBlue
                                }
                            }
                            val courseLabel = associatedCourse?.shortName?.takeIf { it.isNotBlank() }
                                ?: associatedCourse?.name?.takeIf { it.isNotBlank() }
                                ?: "Class"
                            val attRecord = attendance.find { it.classId == session.id && it.date == dateStr }
                            val shiftIn = attendance.find { it.classId == session.id && it.shiftedToDate == dateStr && it.status == "shifted" }
                            val isShifted = shiftIn != null || attRecord?.status == "shifted"
                            val isCancelled = attRecord?.status == "cancelled"
                            val dimmed = isAcademicHoliday || isCancelled
                            val chipColor = if (isShifted) Color(0xFFA64DE6) else courseColor
                            val statusDotColor = when (attRecord?.status) {
                                "present", "attended" -> Color(0xFF40F273)
                                "absent" -> Color(0xFFFF5959)
                                "cancelled", "holiday" -> NeonOrange
                                "shifted" -> TextPrimary
                                else -> if (isShifted) TextPrimary else null
                            }

                            val chipBounds = remember { object { var rect = Rect.Zero } }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(15.dp)
                                    .onGloballyPositioned { if (it.isAttached) chipBounds.rect = it.boundsInWindow() }
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(chipColor.copy(alpha = if (dimmed) 0.13f else if (isCurrentMonth) 0.35f else 0.20f))
                                    .clickable { onClassClick(session, dateStr, chipBounds.rect) }
                                    .padding(horizontal = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = courseLabel,
                                    color = TextPrimary.copy(alpha = if (dimmed) 0.75f else 1f),
                                    fontSize = 8.5.sp,
                                    lineHeight = 10.sp,
                                    letterSpacing = (-0.25).sp,
                                    fontWeight = FontWeight.SemiBold,
                                    textDecoration = if (dimmed) TextDecoration.LineThrough else TextDecoration.None,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (statusDotColor != null) {
                                    Box(
                                        modifier = Modifier
                                            .size(4.dp)
                                            .clip(CircleShape)
                                            .background(statusDotColor)
                                    )
                                }
                            }
                        }
                        is MonthDayEvent.ExamEvent -> {
                            val exam = event.exam
                            val examTimePrefix = exam.examTime.trim().substringBefore(" ")
                            val examLabel = if (examTimePrefix.isNotBlank()) "$examTimePrefix ${exam.title}" else exam.title
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(15.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(NeonPink.copy(alpha = 0.32f))
                                    .clickable { onExamClick(exam) }
                                    .padding(horizontal = 3.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                Text(
                                    text = examLabel,
                                    color = TextPrimary,
                                    fontSize = 8.5.sp,
                                    letterSpacing = (-0.2).sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        is MonthDayEvent.TaskEvent -> {
                            val task = event.task
                            val taskLabel = if (!task.dueTime.isNullOrBlank()) "${task.dueTime} ${task.title}" else task.title
                            val taskBounds = remember { object { var rect = Rect.Zero } }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(15.dp)
                                    .onGloballyPositioned { if (it.isAttached) taskBounds.rect = it.boundsInWindow() }
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(NeonGreen.copy(alpha = 0.30f))
                                    .clickable { onTaskClick(task, taskBounds.rect) }
                                    .padding(horizontal = 3.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                Text(
                                    text = taskLabel,
                                    color = TextPrimary,
                                    fontSize = 8.5.sp,
                                    letterSpacing = (-0.2).sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // "+X more" counter
                if (remainingCount > 0) {
                    Text(
                        text = "+$remainingCount more",
                        color = TextSecondary,
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(start = 2.dp)
                    )
                }
            }
        }
    }
}

/**
 * Computes class sessions for a specific date, factoring in active semester date bounds,
 * day of week match, shifted-out attendance records, and shifted-in attendance records.
 */
fun computeClassesForDate(
    date: LocalDate,
    classes: List<ClassSession>,
    attendance: List<Attendance>,
    activeSemester: Semester?
): List<ClassSession> {
    val isWithinSemester = activeSemester?.let { sem ->
        val dateStr = date.toString()
        dateStr >= sem.startDate && dateStr <= sem.endDate
    } ?: true

    if (!isWithinSemester) return emptyList()

    val dateStr = date.toString()

    // Sessions shifted away from this date
    val shiftedAwayIds = attendance
        .filter { it.status == "shifted" && it.date == dateStr }
        .map { it.classId }
        .toSet()

    val activeClasses = classes.filter {
        it.isActiveOnDate(date) && !shiftedAwayIds.contains(it.id)
    }

    val shiftedInClasses = attendance
        .filter { it.status == "shifted" && it.shiftedToDate == dateStr }
        .mapNotNull { attRecord ->
            val originalSession = classes.find { it.id == attRecord.classId } ?: return@mapNotNull null
            val shiftedDay = date.dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, Locale.US)
            ClassSession(
                id = originalSession.id,
                courseId = originalSession.courseId,
                dayOfWeek = shiftedDay,
                startTime = attRecord.shiftedStartTime ?: originalSession.startTime,
                endTime = attRecord.shiftedEndTime ?: originalSession.endTime,
                room = attRecord.shiftedRoom ?: originalSession.room,
                semesterId = originalSession.semesterId,
                isExtra = originalSession.isExtra,
                extraDate = originalSession.extraDate,
                repeatMode = originalSession.repeatMode
            )
        }

    return (activeClasses + shiftedInClasses)
        .distinctBy { "${it.id}_${it.startTime}_${it.dayOfWeek}" }
        .sortedBy { timeStringToMinutes(it.startTime) }
}

private fun timeStringToMinutes(timeStr: String): Int {
    return try {
        val parts = timeStr.trim().split(":")
        val hours = parts[0].toInt()
        val minutes = if (parts.size > 1) parts[1].take(2).toInt() else 0
        hours * 60 + minutes
    } catch (e: Exception) {
        0
    }
}

private sealed class MonthDayEvent {
    data class HolidayEvent(val holiday: Holiday) : MonthDayEvent()
    data class ExamEvent(val exam: Exam) : MonthDayEvent()
    data class ClassEvent(val session: ClassSession) : MonthDayEvent()
    data class TaskEvent(val task: Task) : MonthDayEvent()
}

