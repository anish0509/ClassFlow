package com.anish18.classflow.features.schedule

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.toColorInt
import com.anish18.classflow.core.data.model.Attendance
import com.anish18.classflow.core.data.model.ClassSession
import com.anish18.classflow.core.data.model.Course
import com.anish18.classflow.core.data.model.Exam
import com.anish18.classflow.core.data.model.Task
import com.anish18.classflow.core.designsystem.theme.*
import java.time.LocalDate

@Composable
internal fun ScheduleSessionCard(
    session: ClassSession,
    dateStr: String,
    courses: List<Course>,
    attendance: List<Attendance>,
    isAcademicHolidayDay: Boolean,
    isDark: Boolean,
    leftOffset: Dp,
    cardY: Dp,
    colWidth: Dp,
    cardHeight: Dp,
    cornerRadius: Dp,
    isCompactBlock: Boolean,
    isExpandedSingleDay: Boolean,
    isAttendanceOriginHidden: Boolean,
    activeBlockKey: String?,
    onClick: (anchorBounds: Rect?, blockKey: String) -> Unit
) {
    val associatedCourse = courses.find { it.id == session.courseId }
    val courseColor = try {
        associatedCourse?.color?.let { Color(it.toColorInt()) } ?: WaterBlue
    } catch (_: Exception) {
        WaterBlue
    }
    val attendanceRecord = attendance.find { it.classId == session.id && it.date == dateStr }
    val shiftedInRecord = attendance.find { it.classId == session.id && it.shiftedToDate == dateStr && it.status == "shifted" }
    val attendanceStatus = attendanceRecord?.status?.lowercase()
    val isPresent = attendanceStatus == "present" || attendanceStatus == "attended"
    val isAbsent = attendanceStatus == "absent"
    val isCancelled = attendanceStatus == "cancelled"
    val isShiftedAway = attendanceStatus == "shifted"
    val isShiftedIn = shiftedInRecord != null
    val isSuspended = isAcademicHolidayDay || isCancelled || isShiftedAway
    val blockTint = if (isShiftedIn || isShiftedAway) NeonPurple else courseColor
    val blockStyle = weekBlockStyle(
        baseColor = blockTint,
        isDark = isDark,
        isSuspended = isSuspended,
        isEmphasizedBorder = isShiftedIn || isShiftedAway
    )
    val rimBorderColor = when {
        isShiftedIn || isShiftedAway -> blockStyle.border
        isCancelled || isAcademicHolidayDay -> NeonOrange.copy(alpha = if (isDark) 0.42f else 0.36f)
        else -> blockStyle.border
    }
    val rimBorderWidth = if (isShiftedIn || isShiftedAway) 1.dp else 0.65.dp
    val statusBadge: Pair<ImageVector, Color>? = when {
        isAcademicHolidayDay -> Icons.Default.WbSunny to NeonGreen
        isPresent -> Icons.Default.CheckCircle to Color(0xFF34C759)
        isAbsent -> Icons.Default.Cancel to Color(0xFFFF453A)
        isCancelled -> Icons.Default.DoNotDisturbOn to Color(0xFFFF9F0A)
        isShiftedIn || isShiftedAway -> Icons.Default.EventRepeat to NeonPurple
        else -> null
    }

    val blockKey = "${session.id}_${dateStr}_${session.startTime}"
    var blockBounds by remember(blockKey) { mutableStateOf<Rect?>(null) }
    var badgeBounds by remember(blockKey) { mutableStateOf<Rect?>(null) }
    val blockShape = RoundedCornerShape(cornerRadius)
    val isOriginBadgeHidden = isExpandedSingleDay && isAttendanceOriginHidden && activeBlockKey == blockKey

    Box(
        modifier = Modifier
            .offset(x = leftOffset, y = cardY)
            .width(colWidth)
            .height(cardHeight)
            .onGloballyPositioned { coords ->
                val b = coords.boundsInWindow()
                if (b != Rect.Zero) blockBounds = b
            }
            .clip(blockShape)
            .background(blockStyle.fill)
            .border(rimBorderWidth, rimBorderColor, blockShape)
            .clickable {
                val useBadgeSeed = isExpandedSingleDay && badgeBounds != null
                                        onClick(if (useBadgeSeed) badgeBounds else blockBounds, blockKey)
            }
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .width(if (isCompactBlock) 3.dp else 3.5.dp)
                .fillMaxHeight()
                .background(blockStyle.stripe)
        )
        val titleColor = if (isExpandedSingleDay) {
            blockStyle.expandedTitle
        } else {
            blockStyle.title
        }
        val subtitleColor = blockStyle.subtitle
        val classRoom = session.room?.takeIf { it.isNotBlank() }
            ?: associatedCourse?.room?.takeIf { it.isNotBlank() }

        if (isExpandedSingleDay) {
            val metaText = buildString {
                append("${session.startTime.take(5)} – ${session.endTime.take(5)}")
                if (!classRoom.isNullOrBlank()) append("  •  $classRoom")
            }
            val expandedPillLabel = when {
                isAcademicHolidayDay -> "HOLIDAY"
                isPresent -> "PRESENT"
                isAbsent -> "ABSENT"
                isCancelled -> "CANCELLED"
                isShiftedIn || isShiftedAway -> "SHIFTED"
                else -> "MARK"
            }
            val expandedPillBg = when {
                isPresent -> Color(0xFF34C759).copy(alpha = 0.22f)
                isAbsent -> Color(0xFFFF453A).copy(alpha = 0.22f)
                isCancelled -> Color(0xFFFF9F0A).copy(alpha = 0.20f)
                isShiftedIn || isShiftedAway -> NeonPurple.copy(alpha = 0.22f)
                else -> if (isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.08f)
            }
            val expandedPillTextCol = when {
                isPresent -> Color(0xFF34C759)
                isAbsent -> Color(0xFFFF453A)
                isCancelled -> Color(0xFFFF9F0A)
                isShiftedIn || isShiftedAway -> NeonPurple
                else -> if (isDark) Color.White.copy(alpha = 0.88f) else Color(0xFF1C1C1E)
            }

            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 13.dp, end = 11.dp, top = 5.dp, bottom = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = associatedCourse?.name?.takeIf { it.isNotBlank() }
                            ?: associatedCourse?.shortName ?: "Class",
                        color = titleColor,
                        fontSize = 13.5.sp,
                        lineHeight = 15.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (cardHeight >= 36.dp) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = metaText,
                            color = subtitleColor,
                            fontSize = 11.sp,
                            lineHeight = 13.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .onGloballyPositioned { coords ->
                            val b = coords.boundsInWindow()
                            if (b != Rect.Zero) badgeBounds = b
                        }
                        .graphicsLayer {
                            alpha = if (isOriginBadgeHidden) 0f else 1f
                        }
                        .clip(CircleShape)
                        .background(expandedPillBg)
                        .padding(horizontal = 9.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    statusBadge?.let { (badgeIcon, badgeColor) ->
                        Icon(
                            imageVector = badgeIcon,
                            contentDescription = null,
                            tint = badgeColor,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                    Text(
                        text = expandedPillLabel,
                        color = expandedPillTextCol,
                        fontSize = 10.sp,
                        lineHeight = 12.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.25.sp,
                        maxLines = 1
                    )
                    if (expandedPillLabel == "MARK") {
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = null,
                            tint = expandedPillTextCol.copy(alpha = 0.85f),
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        start = if (isCompactBlock) 6.dp else 9.dp,
                        end = if (isCompactBlock) 3.dp else 6.dp,
                        top = if (isCompactBlock) 4.dp else 5.5.dp,
                        bottom = if (isCompactBlock) 3.5.dp else 5.dp
                    ),
                verticalArrangement = Arrangement.spacedBy(if (isCompactBlock) 1.5.dp else 2.dp)
            ) {
                val titleText = associatedCourse?.shortName?.takeIf { it.isNotBlank() } ?: "CLASS"
                if (isCompactBlock) {
                    Text(
                        text = titleText,
                        color = titleColor,
                        fontSize = 10.sp,
                        lineHeight = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if ((!classRoom.isNullOrBlank() && cardHeight >= 30.dp) || statusBadge != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (!classRoom.isNullOrBlank() && cardHeight >= 30.dp) {
                                Text(
                                    text = classRoom,
                                    color = subtitleColor,
                                    fontSize = 8.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                            } else {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                            statusBadge?.let { (badgeIcon, badgeColor) ->
                                Icon(
                                    imageVector = badgeIcon,
                                    contentDescription = null,
                                    tint = badgeColor,
                                    modifier = Modifier
                                        .padding(start = 2.dp)
                                        .size(10.dp)
                                )
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = titleText,
                            color = titleColor,
                            fontSize = 11.sp,
                            lineHeight = 13.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        statusBadge?.let { (badgeIcon, badgeColor) ->
                            Icon(
                                imageVector = badgeIcon,
                                contentDescription = null,
                                tint = badgeColor,
                                modifier = Modifier
                                    .padding(start = 2.dp)
                                    .size(12.dp)
                            )
                        }
                    }
                    if (cardHeight >= 36.dp) {
                        val meta = buildString {
                            append("${session.startTime.take(5)}–${session.endTime.take(5)}")
                            if (!classRoom.isNullOrBlank()) append(" • $classRoom")
                        }
                        Text(
                            text = meta,
                            color = subtitleColor,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else if (!classRoom.isNullOrBlank() && cardHeight >= 30.dp) {
                        Text(
                            text = classRoom,
                            color = subtitleColor,
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun ScheduleExamCard(
    exam: Exam,
    courses: List<Course>,
    isDark: Boolean,
    leftOffset: Dp,
    cardY: Dp,
    colWidth: Dp,
    cardHeight: Dp,
    cornerRadius: Dp,
    isCompactBlock: Boolean,
    onClick: () -> Unit
) {
    val examCourse = courses.find { it.id == exam.courseId }
    val examAccent = if (exam.isCompleted) NeonGreen else NeonPink
    val examStyle = weekBlockStyle(
        baseColor = examAccent,
        isDark = isDark,
        isSuspended = exam.isCompleted
    )
    val examShape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = Modifier
            .offset(x = leftOffset, y = cardY)
            .width(colWidth)
            .height(cardHeight)
            .clip(examShape)
            .background(examStyle.fill)
            .border(0.65.dp, examStyle.border, examShape)
            .clickable { onClick() }
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .width(if (isCompactBlock) 3.dp else 3.5.dp)
                .fillMaxHeight()
                .background(examStyle.stripe)
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    start = if (isCompactBlock) 6.dp else 9.dp,
                    end = if (isCompactBlock) 3.dp else 8.dp,
                    top = if (isCompactBlock) 4.dp else 6.dp,
                    bottom = if (isCompactBlock) 3.5.dp else 6.dp
                ),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = if (isCompactBlock) (examCourse?.shortName ?: "EXAM") else "${examCourse?.shortName?.let { "$it: " } ?: ""}${exam.title}",
                color = if (isCompactBlock) examStyle.title else examStyle.expandedTitle,
                fontSize = if (isCompactBlock) 9.5.sp else 12.sp,
                fontWeight = FontWeight.Bold,
                textDecoration = if (exam.isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                maxLines = if (isCompactBlock) 1 else 2,
                overflow = TextOverflow.Ellipsis
            )
            if (isCompactBlock && cardHeight >= 30.dp) {
                Text(
                    text = exam.title,
                    color = examStyle.subtitle,
                    fontSize = 8.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
internal fun ScheduleTaskCard(
    task: Task,
    courses: List<Course>,
    isDark: Boolean,
    leftOffset: Dp,
    cardY: Dp,
    colWidth: Dp,
    cardHeight: Dp,
    cornerRadius: Dp,
    isCompactBlock: Boolean,
    onClick: (Rect) -> Unit
) {
    val taskCourse = courses.find { it.id == task.courseId }
    val isDone = task.status.equals("completed", ignoreCase = true)
    val isOverdue = !isDone && task.dueDate?.let {
        try { LocalDate.parse(it).isBefore(LocalDate.now()) } catch (_: Exception) { false }
    } == true
    val taskColor = when {
        isDone -> NeonGreen
        isOverdue -> NeonRed
        else -> try {
            taskCourse?.color?.let { Color(it.toColorInt()) } ?: NeonOrange
        } catch (_: Exception) {
            NeonOrange
        }
    }
    val taskStyle = weekBlockStyle(
        baseColor = taskColor,
        isDark = isDark,
        isSuspended = isDone
    )
    val taskShape = RoundedCornerShape(cornerRadius)
    val taskBlockBounds = remember { object { var rect = Rect.Zero } }
    Box(
        modifier = Modifier
            .offset(x = leftOffset, y = cardY)
            .width(colWidth)
            .height(cardHeight)
            .onGloballyPositioned { if (it.isAttached) taskBlockBounds.rect = it.boundsInWindow() }
            .clip(taskShape)
            .background(taskStyle.fill)
            .border(0.65.dp, taskStyle.border, taskShape)
            .clickable {
                onClick(taskBlockBounds.rect)
            }
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .width(if (isCompactBlock) 3.dp else 3.5.dp)
                .fillMaxHeight()
                .background(taskStyle.stripe)
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    start = if (isCompactBlock) 6.dp else 9.dp,
                    end = if (isCompactBlock) 3.dp else 6.dp,
                    top = if (isCompactBlock) 3.5.dp else 5.5.dp,
                    bottom = if (isCompactBlock) 3.5.dp else 5.dp
                ),
            verticalArrangement = Arrangement.spacedBy(1.5.dp)
        ) {
            Text(
                text = if (isCompactBlock) (taskCourse?.shortName ?: "TASK") else task.title,
                color = if (isCompactBlock) taskStyle.title else taskStyle.expandedTitle,
                fontSize = if (isCompactBlock) 9.5.sp else 11.sp,
                fontWeight = FontWeight.Bold,
                textDecoration = if (isDone) TextDecoration.LineThrough else TextDecoration.None,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (isCompactBlock && cardHeight >= 28.dp) {
                Text(
                    text = task.title,
                    color = taskStyle.subtitle,
                    fontSize = 8.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
