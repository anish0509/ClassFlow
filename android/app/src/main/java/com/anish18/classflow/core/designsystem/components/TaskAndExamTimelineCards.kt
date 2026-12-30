package com.anish18.classflow.core.designsystem.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anish18.classflow.core.data.model.Course
import com.anish18.classflow.core.data.model.Exam
import com.anish18.classflow.core.data.model.Task
import com.anish18.classflow.core.designsystem.theme.InterFontFamily
import com.anish18.classflow.core.designsystem.theme.NeonGreen
import com.anish18.classflow.core.designsystem.theme.NeonOrange
import com.anish18.classflow.core.designsystem.theme.NeonRed
import com.anish18.classflow.core.designsystem.theme.TextPrimary
import com.anish18.classflow.core.designsystem.theme.TextSecondary
import com.anish18.classflow.core.designsystem.theme.ThemeState
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

// MARK: - 2. Task / Assignment Option 1 Split-Time Card (ScheduleTimelineCards TaskTimelineGlassCard)

@Composable
fun TaskTimelineGlassCard(
    task: Task,
    course: Course?,
    onToggleComplete: () -> Unit,
    onMoreClick: () -> Unit,
    modifier: Modifier = Modifier,
    isOverdue: Boolean = false,
    isActionPillHidden: Boolean = false,
    onPillBounds: (Rect) -> Unit = {}
) {
    val isCompleted = task.status.equals("completed", ignoreCase = true)
    val isHighPriority = !isCompleted && !isOverdue && task.priority.equals("high", ignoreCase = true)
    val accentColor = when {
        isCompleted -> NeonGreen
        isOverdue -> NeonRed
        else -> parseHexColorSafe(course?.color, NeonOrange)
    }

    val timeColumnPrimary = task.dueTime?.takeIf { it.isNotBlank() }?.let { format24HourTime(it) } ?: "ANY"
    val timeColumnSecondary = remember(task.dueDate, task.dueTime) {
        val todayStr = LocalDate.now().toString()
        val due = task.dueDate?.trim()
        if (!due.isNullOrBlank() && due != todayStr) {
            try {
                LocalDate.parse(due).format(DateTimeFormatter.ofPattern("d MMM", Locale.US))
            } catch (_: Exception) { due }
        } else if (!task.dueTime.isNullOrBlank()) {
            "Due"
        } else {
            "Today"
        }
    }
    val timeColumnCaption = when {
        isCompleted -> "DONE"
        isOverdue -> "LATE"
        else -> null
    }

    val metaLine = remember(course?.shortName, isCompleted, isOverdue, isHighPriority, task.priority) {
        buildList {
            add("TASK")
            course?.shortName?.takeIf { it.isNotBlank() }?.let { add(it) }
            if (!isCompleted && !isOverdue && !isHighPriority) {
                task.priority.takeIf { it.isNotBlank() }?.let { add(it.uppercase(Locale.US)) }
            }
        }.joinToString(" • ")
    }

    val pillTint = if (isCompleted) NeonGreen else accentColor
    val density = LocalDensity.current
    val fallbackCheckCenterYPx = with(density) { 33.dp.toPx() }
    val checkTapSize = 38.dp
    val checkTapHalfPx = with(density) { (checkTapSize / 2).toPx() }
    var boxTopInWindowY by remember { mutableFloatStateOf(0f) }
    var checkCenterInBoxY by remember { mutableFloatStateOf(fallbackCheckCenterYPx) }
    val checkboxLabel = if (isCompleted) "Mark task pending" else "Mark task completed"

    Option1CardContainer(
        onClick = onMoreClick,
        modifier = modifier.alpha(if (isCompleted) 0.68f else 1.0f)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = UNIFORM_CARD_MIN_HEIGHT)
                .height(IntrinsicSize.Min)
        ) {
            TimelineSplitTimeColumn(
                primaryText = timeColumnPrimary,
                secondaryText = timeColumnSecondary,
                captionText = timeColumnCaption,
                primaryColor = if (!isCompleted && isOverdue) NeonRed else TextPrimary,
                captionColor = if (isCompleted) NeonGreen else NeonRed
            )

            TimelineAccentStripe(
                color = accentColor,
                modifier = Modifier.padding(start = 8.dp, top = 14.dp, bottom = 14.dp)
            )

            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 16.dp, top = 9.dp, bottom = 9.dp)
                    .onGloballyPositioned { coords ->
                        boxTopInWindowY = coords.positionInWindow().y
                    }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 21.dp)
                            .padding(end = 92.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = metaLine,
                            fontSize = 11.sp,
                            lineHeight = 14.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = InterFontFamily,
                            color = accentColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )

                        if ((!isCompleted && isOverdue) || isHighPriority) {
                            val badgeColor = if (isOverdue) NeonRed else NeonOrange
                            val badgeText = if (isOverdue) "OVERDUE" else "HIGH"
                            Surface(
                                shape = CircleShape,
                                color = badgeColor.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = badgeText,
                                    fontSize = 9.5.sp,
                                    lineHeight = 12.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontFamily = InterFontFamily,
                                    color = badgeColor,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.5.dp)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.padding(top = 1.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Icon(
                            imageVector = if (isCompleted) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                            contentDescription = null,
                            tint = if (isCompleted) NeonGreen else accentColor,
                            modifier = Modifier
                                .size(18.dp)
                                .onGloballyPositioned { coords ->
                                    checkCenterInBoxY = (coords.positionInWindow().y - boxTopInWindowY) + (coords.size.height / 2f)
                                }
                        )

                        Text(
                            text = task.title,
                            fontSize = 15.sp,
                            lineHeight = 18.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = InterFontFamily,
                            color = if (isCompleted) TextSecondary else TextPrimary,
                            textDecoration = if (isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (!task.description.isNullOrBlank()) {
                        Text(
                            text = task.description,
                            fontSize = 11.5.sp,
                            lineHeight = 14.sp,
                            fontWeight = FontWeight.Medium,
                            fontFamily = InterFontFamily,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 5.dp)
                        )
                    } else if (!course?.name.isNullOrBlank()) {
                        val linkedCourseName = course?.name.orEmpty()
                        Row(
                            modifier = Modifier.padding(top = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Book,
                                contentDescription = null,
                                tint = TextSecondary,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = linkedCourseName,
                                fontSize = 11.5.sp,
                                lineHeight = 14.sp,
                                fontWeight = FontWeight.Medium,
                                fontFamily = InterFontFamily,
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Expanded checkbox hit target aligned to the inline 18.dp icon without inflating card height.
                Box(
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                x = 0,
                                y = (checkCenterInBoxY - checkTapHalfPx).toInt().coerceAtLeast(0)
                            )
                        }
                        .size(checkTapSize)
                        .clip(CircleShape)
                        .semantics {
                            role = Role.Checkbox
                            contentDescription = checkboxLabel
                            toggleableState = if (isCompleted) ToggleableState.On else ToggleableState.Off
                        }
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onToggleComplete
                        )
                )

                TimelineActionPillLabel(
                    text = if (isCompleted) "Done" else "Mark",
                    icon = if (isCompleted) Icons.Default.CheckCircle else Icons.Outlined.CheckCircle,
                    tint = pillTint,
                    isEmphasized = isCompleted,
                    showChevron = true,
                    isHidden = isActionPillHidden,
                    onPillBounds = onPillBounds,
                    onClick = onMoreClick,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(y = (-12).dp)
                )
            }
        }
    }
}

// MARK: - 3. Exam / Test Option 1 Split-Time Card (ScheduleTimelineCards ExamTimelineGlassCard)

@Composable
fun ExamTimelineGlassCard(
    exam: Exam,
    course: Course?,
    @Suppress("UNUSED_PARAMETER") onToggleComplete: () -> Unit,
    onMoreClick: () -> Unit,
    modifier: Modifier = Modifier,
    isActionPillHidden: Boolean = false,
    onPillBounds: (Rect) -> Unit = {}
) {
    val isDark = ThemeState.isDark
    val pinkAccent = if (isDark) Color(0xFFFF375F) else Color(0xFFFF2D55)
    val accentColor = if (exam.isCompleted) NeonGreen else pinkAccent

    val (startTimeText, endTimeText) = remember(exam.examTime) {
        val trimmed = exam.examTime.trim()
        val parts = trimmed.split("-", "–").map { it.trim() }.filter { it.isNotEmpty() }
        when {
            parts.size >= 2 -> format24HourTime(parts[0]) to format24HourTime(parts[1])
            parts.size == 1 -> format24HourTime(parts[0]) to null
            else -> "EXAM" to null
        }
    }

    val metaLine = remember(exam.examType, course?.shortName, exam.location) {
        buildList {
            add(exam.examType.uppercase())
            course?.shortName?.takeIf { it.isNotBlank() }?.let { add(it) }
            exam.location?.takeIf { it.isNotBlank() }?.let { add(it) }
        }.joinToString(" • ")
    }

    val titleText = remember(course?.name, exam.title) {
        if (course != null && course.name.isNotBlank()) "${course.name}: ${exam.title}" else exam.title
    }

    Option1CardContainer(
        onClick = onMoreClick,
        modifier = modifier.alpha(if (exam.isCompleted) 0.68f else 1.0f)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = UNIFORM_CARD_MIN_HEIGHT)
                .height(IntrinsicSize.Min)
        ) {
            TimelineSplitTimeColumn(
                primaryText = startTimeText,
                secondaryText = endTimeText,
                captionText = if (exam.isCompleted) "DONE" else "EXAM",
                primaryColor = TextPrimary,
                captionColor = accentColor
            )

            TimelineAccentStripe(
                color = accentColor,
                modifier = Modifier.padding(start = 8.dp, top = 14.dp, bottom = 14.dp)
            )

            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 10.dp, end = 16.dp, top = 9.dp, bottom = 9.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 21.dp)
                            .padding(end = 92.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = metaLine,
                            fontSize = 11.sp,
                            lineHeight = 14.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = InterFontFamily,
                            color = accentColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Text(
                        text = titleText,
                        fontSize = 15.sp,
                        lineHeight = 18.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = InterFontFamily,
                        color = if (exam.isCompleted) TextSecondary else TextPrimary,
                        textDecoration = if (exam.isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 1.dp, end = 4.dp)
                    )

                    if (!exam.notes.isNullOrBlank()) {
                        Text(
                            text = exam.notes,
                            fontSize = 11.5.sp,
                            lineHeight = 14.sp,
                            fontWeight = FontWeight.Medium,
                            fontFamily = InterFontFamily,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 5.dp)
                        )
                    }
                }

                TimelineActionPillLabel(
                    text = if (exam.isCompleted) "Done" else "Mark",
                    icon = if (exam.isCompleted) Icons.Default.CheckCircle else Icons.Outlined.CheckCircle,
                    tint = accentColor,
                    isEmphasized = exam.isCompleted,
                    showChevron = true,
                    isHidden = isActionPillHidden,
                    onPillBounds = onPillBounds,
                    onClick = onMoreClick,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(y = (-12).dp)
                )
            }
        }
    }
}
