package com.anish18.classflow.features.schedule

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.core.graphics.toColorInt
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
import java.time.LocalTime
import java.util.Locale

@Composable
internal fun ScheduleTimedGridPage(
    page: Int,
    viewMode: ScheduleViewMode,
    baseMonday: LocalDate,
    baseDate: LocalDate,
    threeDayBaseDate: LocalDate,
    contentWidth: Dp,
    totalWidth: Dp,
    hourHeight: Dp,
    startHour: Int,
    totalHours: Int,
    untimedRowHeight: Dp,
    verticalScrollState: ScrollState,
    isDark: Boolean,
    activeSemester: Semester?,
    courses: List<Course>,
    classes: List<ClassSession>,
    attendance: List<Attendance>,
    holidays: List<Holiday>,
    tasks: List<Task>,
    exams: List<Exam>,
    showTasksOnTimetable: Boolean,
    activeBlockKey: String?,
    isAttendanceOriginHidden: Boolean,
    onDayHeaderClick: (LocalDate) -> Unit,
    onClassClick: (ClassSession, String, Rect?, String) -> Unit,
    onExamClick: (Exam) -> Unit,
    onTaskClick: (Task, Rect) -> Unit
) {
            val pageOffset = (page - 5000).toLong()
            val targetWeekDays = remember(page, viewMode, baseMonday, baseDate, threeDayBaseDate) {
                when (viewMode) {
                ScheduleViewMode.DAY_1 -> {
                    val date = baseDate.plusDays(pageOffset)
                    val dayName = date.dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, Locale.US)
                    listOf(dayName to date)
                }
                ScheduleViewMode.DAY_3 -> {
                    val startDate = threeDayBaseDate.plusDays(pageOffset * 3L)
                    (0..2).map { offset ->
                        val date = startDate.plusDays(offset.toLong())
                        val dayName = date.dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, Locale.US)
                        dayName to date
                    }
                }
                else -> {
                    val startDate = baseMonday.plusDays(pageOffset * 7L)
                    (0..6).map { offset ->
                        val date = startDate.plusDays(offset.toLong())
                        val dayName = date.dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, Locale.US)
                        dayName to date
                    }
                }
            }
        }
    val numDays = targetWeekDays.size
    val columnWidth = if (contentWidth > 0.dp) contentWidth / numDays else (totalWidth / numDays)

    Column(modifier = Modifier.fillMaxSize()) {
        // Week Calendar Grid Header (Mon - Sun) matching iOS WeekView
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(58.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            targetWeekDays.forEach { (dayName, date) ->
                val isTodayDate = date.isEqual(LocalDate.now())
                val targetDateStr = date.toString()
                val dayHolidays = holidays.filter { it.date == targetDateStr }
                val isHolidayDay = dayHolidays.isNotEmpty()

                Box(
                    modifier = Modifier
                        .width(columnWidth)
                        .fillMaxHeight()
                        .padding(horizontal = 2.dp, vertical = 3.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            onDayHeaderClick(date)
                        }
                        .padding(vertical = 3.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = dayName.take(3).uppercase(),
                            color = when {
                                isHolidayDay -> NeonGreen
                                isTodayDate -> WaterBlue
                                else -> TextSecondary
                            },
                            fontSize = 10.sp,
                            fontWeight = if (isTodayDate) FontWeight.Bold else FontWeight.SemiBold,
                            letterSpacing = 0.5.sp
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isTodayDate) {
                                            if (isDark) Color.White else WaterBlue
                                        } else Color.Transparent
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = date.dayOfMonth.toString(),
                                    color = when {
                                        isTodayDate -> if (isDark) Color.Black else Color.White
                                        isHolidayDay -> NeonGreen
                                        else -> TextPrimary
                                    },
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            if (isHolidayDay) {
                                Box(
                                    modifier = Modifier
                                        .size(4.5.dp)
                                        .clip(CircleShape)
                                        .background(NeonGreen)
                                )
                            }
                        }
                    }
                }
            }
        }

        if (untimedRowHeight > 0.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(untimedRowHeight)
                    .padding(bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                targetWeekDays.forEach { (_, date) ->
                    val dateStr = date.toString()
                    val untimed = remember(tasks, dateStr, showTasksOnTimetable) {
                        if (showTasksOnTimetable) {
                            tasks.filter { it.dueDate == dateStr && it.dueTime.isNullOrBlank() }
                        } else emptyList()
                    }
                    Box(
                        modifier = Modifier
                            .width(columnWidth)
                            .fillMaxHeight()
                            .padding(horizontal = 2.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (untimed.isNotEmpty()) {
                            val firstTask = untimed.first()
                            val taskCourse = courses.find { it.id == firstTask.courseId }
                            val taskCourseColor = try {
                                taskCourse?.color?.let { Color(it.toColorInt()) } ?: NeonOrange
                            } catch (_: Exception) {
                                NeonOrange
                            }
                            val isTaskDone = firstTask.status.equals("completed", ignoreCase = true)
                            val isTaskOverdue = !isTaskDone && firstTask.dueDate?.let {
                                try { LocalDate.parse(it).isBefore(LocalDate.now()) } catch (_: Exception) { false }
                            } == true
                            val pillColor = when {
                                isTaskDone -> NeonGreen
                                isTaskOverdue -> NeonRed
                                else -> taskCourseColor
                            }
                            val compactLabel = if (untimed.size > 1) "${firstTask.title} +${untimed.size - 1}" else firstTask.title
                            val chipBounds = remember { object { var rect = Rect.Zero } }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .onGloballyPositioned { if (it.isAttached) chipBounds.rect = it.boundsInWindow() }
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(pillColor.copy(alpha = 0.22f))
                                    .clickable {
                                        onTaskClick(firstTask, chipBounds.rect)
                                    }
                                    .padding(horizontal = if (numDays > 3) 4.dp else 6.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = if (isTaskDone) Icons.Default.CheckCircle else Icons.Default.Flag,
                                    contentDescription = null,
                                    tint = pillColor,
                                    modifier = Modifier.size(if (numDays > 3) 8.dp else 9.5.dp)
                                )
                                Text(
                                    text = compactLabel,
                                    color = TextPrimary,
                                    fontSize = if (numDays > 3) 8.5.sp else 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    textDecoration = if (isTaskDone) TextDecoration.LineThrough else TextDecoration.None,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(0.5.dp)
                    .background(FrostedGlassBorder.copy(alpha = if (isDark) 0.10f else 0.08f))
            )
        }

        // Timetable Scrollable Grid Container
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(verticalScrollState)
        ) {
            Box(
                modifier = Modifier
                    .width(columnWidth * numDays)
                    .height(hourHeight * totalHours + 108.dp)
            ) {
                // Crisp horizontal hourly divider lines
                val hLineColor = if (isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.08f)
                (0..totalHours).forEach { i ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .offset(y = hourHeight * i)
                            .height(0.5.dp)
                            .background(hLineColor)
                    )
                }

                // Subtle vertical day divider lines
                val vLineColor = if (isDark) Color.White.copy(alpha = 0.07f) else Color.Black.copy(alpha = 0.06f)
                (0..numDays).forEach { i ->
                    Box(
                        modifier = Modifier
                            .offset(x = columnWidth * i)
                            .height(hourHeight * totalHours)
                            .width(0.5.dp)
                            .background(vLineColor)
                    )
                }

                // Today Column Light Glow
                targetWeekDays.forEachIndexed { dayIndex, (_, date) ->
                    if (date.isEqual(LocalDate.now())) {
                        Box(
                            modifier = Modifier
                                .offset(x = columnWidth * dayIndex)
                                .width(columnWidth)
                                .height(hourHeight * totalHours)
                                .background(
                                    if (isDark) Color.White.copy(alpha = 0.025f)
                                    else Color.Black.copy(alpha = 0.015f)
                                )
                                .border(
                                    width = 0.8.dp,
                                    color = if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.05f)
                                )
                        )
                    }
                }

                // Unified iOS WeekDayLayout: Sessions + Exams + Timed Tasks sharing horizontal lanes cleanly
                targetWeekDays.forEachIndexed { dayIndex, (_, date) ->
                    val isWithinSemester = activeSemester?.let { sem ->
                        val dStr = date.toString()
                        dStr >= sem.startDate && dStr <= sem.endDate
                    } ?: true

                    val dateStr = date.toString()
                    val dayClasses = if (isWithinSemester) {
                        val activeClasses = classes.filter { it.isActiveOnDate(date) }
                        val shiftedInClasses = attendance.filter { it.status == "shifted" && it.shiftedToDate == dateStr }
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
                        (activeClasses + shiftedInClasses).distinctBy { "${it.id}_${it.startTime}_${it.dayOfWeek}" }
                    } else {
                        emptyList()
                    }

                    val dayExams = exams.filter { it.examDate == dateStr }
                    val dayTimedTasks = if (showTasksOnTimetable) {
                        tasks.filter { it.dueDate == dateStr && !it.dueTime.isNullOrBlank() }
                    } else emptyList()

                    val dayGridItems = remember(dayClasses, dayExams, dayTimedTasks) {
                        buildList {
                            dayClasses.forEach { session ->
                                val sMin = timeToMinutes(session.startTime)
                                val eMin = timeToMinutes(session.endTime)
                                if (sMin >= 0 && eMin > sMin) {
                                    add(WeekGridItem.SessionItem(session, "cls_${session.id}_${session.startTime}", sMin, eMin))
                                }
                            }
                            dayExams.forEach { exam ->
                                val sMin = timeToMinutes(exam.examTime.ifBlank { "10:00" })
                                if (sMin >= 0) {
                                    add(WeekGridItem.ExamItem(exam, "exam_${exam.id}", sMin, sMin + 45))
                                }
                            }
                            dayTimedTasks.forEach { task ->
                                val due = task.dueTime ?: return@forEach
                                val sMin = timeToMinutes(due)
                                if (sMin >= 0) {
                                    add(WeekGridItem.TaskItem(task, "task_${task.id}", sMin, sMin + 30))
                                }
                            }
                        }
                    }

                    val placedItems = remember(dayGridItems) { layoutWeekDayItems(dayGridItems) }
                    val isAcademicHolidayDay = holidays.any { it.date == dateStr && it.isAcademic }

                    placedItems.forEach { placed ->
                        val startOffsetMin = (placed.item.startMin - startHour * 60).coerceAtLeast(0)
                        val durationMin = (placed.item.endMin - placed.item.startMin).coerceAtLeast(22)
                        val baseCardWidth = columnWidth - 4.dp
                        val colWidth = baseCardWidth / placed.laneCount
                        val leftOffset = columnWidth * dayIndex + 2.dp + (colWidth * placed.columnIndex)
                        val cardY = (startOffsetMin.toFloat() / 60f * hourHeight.value).dp
                        val cardHeight = (durationMin.toFloat() / 60f * hourHeight.value).dp
                        val isCompactBlock = numDays > 3 || placed.laneCount > 1
                        val cornerRadius = if (isCompactBlock) 7.dp else 11.dp
                        when (val gridItem = placed.item) {
                            is WeekGridItem.SessionItem -> ScheduleSessionCard(
                                session = gridItem.session,
                                dateStr = dateStr,
                                courses = courses,
                                attendance = attendance,
                                isAcademicHolidayDay = isAcademicHolidayDay,
                                isDark = isDark,
                                leftOffset = leftOffset,
                                cardY = cardY,
                                colWidth = colWidth,
                                cardHeight = cardHeight,
                                cornerRadius = cornerRadius,
                                isCompactBlock = isCompactBlock,
                                isExpandedSingleDay = numDays == 1 && placed.laneCount == 1,
                                isAttendanceOriginHidden = isAttendanceOriginHidden,
                                activeBlockKey = activeBlockKey,
                                onClick = { anchorBounds, blockKey ->
                                    onClassClick(gridItem.session, dateStr, anchorBounds, blockKey)
                                }
                            )

                            is WeekGridItem.ExamItem -> ScheduleExamCard(
                                exam = gridItem.exam,
                                courses = courses,
                                isDark = isDark,
                                leftOffset = leftOffset,
                                cardY = cardY,
                                colWidth = colWidth,
                                cardHeight = cardHeight,
                                cornerRadius = cornerRadius,
                                isCompactBlock = isCompactBlock,
                                onClick = { onExamClick(gridItem.exam) }
                            )

                            is WeekGridItem.TaskItem -> ScheduleTaskCard(
                                task = gridItem.task,
                                courses = courses,
                                isDark = isDark,
                                leftOffset = leftOffset,
                                cardY = cardY,
                                colWidth = colWidth,
                                cardHeight = cardHeight,
                                cornerRadius = cornerRadius,
                                isCompactBlock = isCompactBlock,
                                onClick = { bounds -> onTaskClick(gridItem.task, bounds) }
                            )
                        }
                                    }
                                }

                                // Pulsing Neon Live Time Laser Line
                                val now = LocalTime.now()
                                val totalCurrentMin = now.hour * 60 + now.minute - (startHour * 60)
                                if (totalCurrentMin in 0..(totalHours * 60)) {
                                    val trackerY = (totalCurrentMin.toFloat() / 60f * hourHeight.value).dp
                                    val todayIndex = targetWeekDays.indexOfFirst { it.second.isEqual(LocalDate.now()) }
                                    if (todayIndex != -1) {
                                        val leftOffset = columnWidth * todayIndex
                                        Box(
                                            modifier = Modifier
                                                .offset(x = leftOffset, y = trackerY - 2.dp)
                                                .width(columnWidth)
                                                .height(6.dp)
                                                .zIndex(6f),
                                            contentAlignment = Alignment.CenterStart
                                        ) {
                                            // Current Time Indicator Line matching iOS red time bar
                                            val liveLineRed = if (isDark) Color(0xFFFF453A) else Color(0xFFFF3B30)
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(2.dp)
                                                    .background(
                                                        Brush.horizontalGradient(
                                                            listOf(
                                                                liveLineRed,
                                                                liveLineRed.copy(alpha = 0.72f)
                                                            )
                                                        )
                                                    )
                                            )
                                            // Glowing Core Pulse Dot
                                            Box(
                                                modifier = Modifier
                                                    .size(8.dp)
                                                    .clip(CircleShape)
                                                    .background(liveLineRed)
                                                    .border(1.5.dp, Color.White, CircleShape)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
}
