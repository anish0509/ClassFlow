package com.anish18.classflow.features.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anish18.classflow.core.data.model.Attendance
import com.anish18.classflow.core.data.model.ClassSession
import com.anish18.classflow.core.data.model.Course
import com.anish18.classflow.core.data.model.Exam
import com.anish18.classflow.core.data.model.Holiday
import com.anish18.classflow.core.data.model.Task
import com.anish18.classflow.core.designsystem.components.ClassSessionGlassCard
import com.anish18.classflow.core.designsystem.components.ExamTimelineGlassCard
import com.anish18.classflow.core.designsystem.components.LiquidCard
import com.anish18.classflow.core.designsystem.components.TaskTimelineGlassCard
import com.anish18.classflow.core.designsystem.components.liquidCascadeItem
import com.anish18.classflow.core.designsystem.components.parseMinutesFromTimeString
import com.anish18.classflow.core.designsystem.layout.LocalClassFlowLayoutSpec
import com.anish18.classflow.core.designsystem.layout.responsiveMaxWidth
import com.anish18.classflow.core.designsystem.theme.NeonGreen
import com.anish18.classflow.core.designsystem.theme.NeonRed
import com.anish18.classflow.core.designsystem.theme.TextPrimary
import com.anish18.classflow.core.designsystem.theme.TextSecondary
import com.anish18.classflow.core.designsystem.theme.ThemeState
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private sealed interface TodayTimelineItem {
    val sortMinutes: Int
    val kindPriority: Int
    val uniqueKey: String

    data class ClassItem(
        val session: ClassSession,
        val isShiftedAway: Boolean,
        override val sortMinutes: Int,
        override val kindPriority: Int,
        override val uniqueKey: String
    ) : TodayTimelineItem

    data class TimedTaskItem(
        val task: Task,
        override val sortMinutes: Int,
        override val kindPriority: Int = 2,
        override val uniqueKey: String
    ) : TodayTimelineItem

    data class ExamItem(
        val exam: Exam,
        override val sortMinutes: Int,
        override val kindPriority: Int = 0,
        override val uniqueKey: String
    ) : TodayTimelineItem
}

private fun formatShortShiftDate(dateStr: String?): String {
    if (dateStr.isNullOrBlank()) return ""
    return try {
        LocalDate.parse(dateStr).format(DateTimeFormatter.ofPattern("d MMM", Locale.US))
    } catch (_: Exception) {
        dateStr
    }
}

/**
 * ClassFlow Chronological Option 1 Split-Time Timeline for a single selected day on Today view.
 * Combines Classes, Exams, and Timed Tasks in chronological order, plus Overdue Tasks and Anytime Tasks.
 */
@Composable
fun HomeChronologicalTimeline(
    targetDate: LocalDate,
    currentHoliday: Holiday?,
    isAcademicHolidayDay: Boolean,
    classesForTargetDate: List<ClassSession>,
    tasksForTargetDate: List<Task>,
    examsForTargetDate: List<Exam>,
    overdueTasks: List<Task>,
    courses: List<Course>,
    attendance: List<Attendance>,
    onHolidayClick: () -> Unit,
    onClassClick: (ClassSession, Rect, String) -> Unit,
    hiddenClassSessionKey: String? = null,
    hiddenTaskId: String? = null,
    hiddenExamId: Long? = null,
    onHolidayBlockedClassClick: () -> Unit,
    onToggleTask: (Task) -> Unit,
    onTaskOptionsClick: (Task, Rect) -> Unit,
    onToggleExam: (Exam) -> Unit,
    onExamOptionsClick: (Exam, Rect) -> Unit,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
    topContentPadding: Dp = 0.dp,
    topSpacerHeight: Dp = 0.dp
) {
    val targetDateStr = targetDate.toString()
    val isDark = ThemeState.isDark
    val isTodayTarget = targetDate.isEqual(LocalDate.now())

    val timedEntries = remember(classesForTargetDate, tasksForTargetDate, examsForTargetDate, attendance, targetDateStr) {
        val classItems = classesForTargetDate.mapIndexed { idx, session ->
            val attRecord = attendance.find { it.classId == session.id && it.date == targetDateStr }
            val shiftedInRecord = attendance.find { it.classId == session.id && it.shiftedToDate == targetDateStr && it.status == "shifted" }
            val matchesShiftedTarget = shiftedInRecord != null &&
                session.startTime == (shiftedInRecord.shiftedStartTime ?: session.startTime) &&
                session.endTime == (shiftedInRecord.shiftedEndTime ?: session.endTime) &&
                session.room == (shiftedInRecord.shiftedRoom ?: session.room)
            val isShiftedAway = attRecord?.status == "shifted" &&
                (shiftedInRecord == null || shiftedInRecord.date != targetDateStr || !matchesShiftedTarget)
            TodayTimelineItem.ClassItem(
                session = session,
                isShiftedAway = isShiftedAway,
                sortMinutes = parseMinutesFromTimeString(session.startTime) ?: (99 * 60 + idx),
                kindPriority = if (isShiftedAway) 3 else 1,
                uniqueKey = "cls_${session.id}_${session.startTime}_$idx"
            )
        }
        val examItems = examsForTargetDate.map { exam ->
            TodayTimelineItem.ExamItem(
                exam = exam,
                sortMinutes = parseMinutesFromTimeString(exam.examTime) ?: (23 * 60 + 50),
                uniqueKey = "exam_${exam.id}"
            )
        }
        val timedTaskItems = tasksForTargetDate
            .filter { !it.dueTime.isNullOrBlank() }
            .map { task ->
                TodayTimelineItem.TimedTaskItem(
                    task = task,
                    sortMinutes = parseMinutesFromTimeString(task.dueTime) ?: (23 * 60 + 59),
                    uniqueKey = "task_${task.id}"
                )
            }
        (classItems + examItems + timedTaskItems).sortedWith(
            compareBy<TodayTimelineItem>({ it.sortMinutes }, { it.kindPriority })
        )
    }

    val anytimeTasks = remember(tasksForTargetDate) {
        tasksForTargetDate.filter { it.dueTime.isNullOrBlank() }
    }

    val layoutSpec = LocalClassFlowLayoutSpec.current
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .responsiveMaxWidth(layoutSpec.contentMaxWidth)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(
                top = topContentPadding,
                start = layoutSpec.horizontalPadding,
                end = layoutSpec.horizontalPadding,
                bottom = layoutSpec.bottomScrollPadding
            )
    ) {
        if (topSpacerHeight > 0.dp) {
            item(key = "home_header_spacer_$targetDateStr") {
                Spacer(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(topSpacerHeight)
                )
            }
        }
        if (currentHoliday != null) {
            item(key = "holiday_banner_$targetDateStr") {
                LiquidCard(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = onHolidayClick,
                    glowColor = NeonGreen
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(NeonGreen.copy(alpha = if (isDark) 0.18f else 0.15f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.WbSunny,
                                contentDescription = null,
                                tint = NeonGreen,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = if (isAcademicHolidayDay) "ACADEMIC HOLIDAY" else "HOLIDAY",
                                color = NeonGreen,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.6.sp
                            )
                            Text(
                                text = currentHoliday.reason,
                                color = TextPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }

        if (overdueTasks.isNotEmpty()) {
            item(key = "overdue_header_$targetDateStr") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp, bottom = 2.dp, start = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(NeonRed)
                    )
                    Text(
                        text = "OVERDUE",
                        color = NeonRed,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp
                    )
                }
            }

            itemsIndexed(overdueTasks, key = { _, task -> "overdue_${task.id}_$targetDateStr" }) { idx, task ->
                val course = courses.find { it.id == task.courseId }
                val boundsHolder = remember { object { var card = Rect.Zero; var pill = Rect.Zero } }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidCascadeItem(index = idx, key = targetDateStr)
                        .onGloballyPositioned { coords -> boundsHolder.card = coords.boundsInWindow() }
                ) {
                    TaskTimelineGlassCard(
                        task = task,
                        course = course,
                        isOverdue = true,
                        isActionPillHidden = (hiddenTaskId == task.id),
                        onToggleComplete = { onToggleTask(task) },
                        onMoreClick = {
                            onTaskOptionsClick(task, boundsHolder.pill.takeIf { it != Rect.Zero } ?: boundsHolder.card)
                        },
                        onPillBounds = { boundsHolder.pill = it }
                    )
                }
            }
        }

        itemsIndexed(timedEntries, key = { _, entry -> "${entry.uniqueKey}_$targetDateStr" }) { index, entry ->
            when (entry) {
                is TodayTimelineItem.ClassItem -> {
                    val session = entry.session
                    val associatedCourse = courses.find { it.id == session.courseId }
                    val attendanceRecord = remember(attendance, session.id, targetDateStr) {
                        attendance.find { it.classId == session.id && it.date == targetDateStr }
                    }
                    val shiftedInRecord = remember(attendance, session.id, targetDateStr) {
                        attendance.find { it.classId == session.id && it.shiftedToDate == targetDateStr && it.status == "shifted" }
                    }
                    val isShiftedAway = entry.isShiftedAway
                    val status = attendanceRecord?.status
                    val effectiveStatus = when {
                        isAcademicHolidayDay -> "holiday"
                        isShiftedAway -> "shifted"
                        shiftedInRecord != null -> status?.takeIf { it != "shifted" }
                        else -> status
                    }
                    val shiftedFromLabel = when {
                        !isShiftedAway && shiftedInRecord != null -> formatShortShiftDate(shiftedInRecord.date)
                        else -> null
                    }
                    val shiftedNote = if (isShiftedAway && attendanceRecord != null) {
                        "Shifted to ${formatShortShiftDate(attendanceRecord.shiftedToDate)}"
                    } else null

                    val boundsHolder = remember { object { var card = Rect.Zero; var pill = Rect.Zero } }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidCascadeItem(index = index, key = targetDateStr)
                            .onGloballyPositioned { coords -> boundsHolder.card = coords.boundsInWindow() }
                    ) {
                        ClassSessionGlassCard(
                            session = session,
                            course = associatedCourse,
                            attendanceStatus = effectiveStatus,
                            shiftedFromLabel = shiftedFromLabel,
                            isHoliday = isAcademicHolidayDay,
                            isShiftedAway = isShiftedAway,
                            shiftedNote = shiftedNote,
                            selectedDate = targetDate,
                            isActionPillHidden = hiddenClassSessionKey == "${entry.uniqueKey}_$targetDateStr",
                            onCardClick = {
                                if (isAcademicHolidayDay) {
                                    onHolidayBlockedClassClick()
                                } else {
                                    onClassClick(
                                        session,
                                        boundsHolder.pill.takeIf { it != Rect.Zero } ?: boundsHolder.card,
                                        "${entry.uniqueKey}_$targetDateStr"
                                    )
                                }
                            },
                            onActionPillClick = {
                                if (isAcademicHolidayDay) {
                                    onHolidayBlockedClassClick()
                                } else {
                                    onClassClick(
                                        session,
                                        boundsHolder.pill.takeIf { it != Rect.Zero } ?: boundsHolder.card,
                                        "${entry.uniqueKey}_$targetDateStr"
                                    )
                                }
                            },
                            onPillBounds = { boundsHolder.pill = it }
                        )
                    }
                }

                is TodayTimelineItem.ExamItem -> {
                    val exam = entry.exam
                    val associatedCourse = courses.find { it.id == exam.courseId }
                    val boundsHolder = remember { object { var card = Rect.Zero; var pill = Rect.Zero } }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidCascadeItem(index = index, key = targetDateStr)
                            .onGloballyPositioned { coords -> boundsHolder.card = coords.boundsInWindow() }
                    ) {
                        ExamTimelineGlassCard(
                            exam = exam,
                            course = associatedCourse,
                            isActionPillHidden = (hiddenExamId == exam.id),
                            onToggleComplete = { onToggleExam(exam) },
                            onMoreClick = {
                                onExamOptionsClick(exam, boundsHolder.pill.takeIf { it != Rect.Zero } ?: boundsHolder.card)
                            },
                            onPillBounds = { boundsHolder.pill = it }
                        )
                    }
                }

                is TodayTimelineItem.TimedTaskItem -> {
                    val task = entry.task
                    val associatedCourse = courses.find { it.id == task.courseId }
                    val boundsHolder = remember { object { var card = Rect.Zero; var pill = Rect.Zero } }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidCascadeItem(index = index, key = targetDateStr)
                            .onGloballyPositioned { coords -> boundsHolder.card = coords.boundsInWindow() }
                    ) {
                        TaskTimelineGlassCard(
                            task = task,
                            course = associatedCourse,
                            isOverdue = false,
                            isActionPillHidden = (hiddenTaskId == task.id),
                            onToggleComplete = { onToggleTask(task) },
                            onMoreClick = {
                                onTaskOptionsClick(task, boundsHolder.pill.takeIf { it != Rect.Zero } ?: boundsHolder.card)
                            },
                            onPillBounds = { boundsHolder.pill = it }
                        )
                    }
                }
            }
        }

        if (anytimeTasks.isNotEmpty()) {
            item(key = "anytime_tasks_header_$targetDateStr") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp, bottom = 2.dp, start = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (isTodayTarget) "DUE TODAY • ANYTIME" else "ANYTIME",
                        color = TextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp
                    )
                }
            }

            itemsIndexed(anytimeTasks, key = { _, task -> "anytime_${task.id}_$targetDateStr" }) { idx, task ->
                val associatedCourse = courses.find { it.id == task.courseId }
                val boundsHolder = remember { object { var card = Rect.Zero; var pill = Rect.Zero } }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidCascadeItem(index = timedEntries.size + idx, key = targetDateStr)
                        .onGloballyPositioned { coords -> boundsHolder.card = coords.boundsInWindow() }
                ) {
                    TaskTimelineGlassCard(
                        task = task,
                        course = associatedCourse,
                        isOverdue = false,
                        isActionPillHidden = (hiddenTaskId == task.id),
                        onToggleComplete = { onToggleTask(task) },
                        onMoreClick = {
                            onTaskOptionsClick(task, boundsHolder.pill.takeIf { it != Rect.Zero } ?: boundsHolder.card)
                        },
                        onPillBounds = { boundsHolder.pill = it }
                    )
                }
            }
        }
    }
    }
}
