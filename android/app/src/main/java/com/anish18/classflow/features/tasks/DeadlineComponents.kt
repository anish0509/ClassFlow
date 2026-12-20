package com.anish18.classflow.features.tasks

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anish18.classflow.core.data.model.Course
import com.anish18.classflow.core.data.model.Exam
import com.anish18.classflow.core.data.model.Task
import com.anish18.classflow.core.designsystem.components.*
import com.anish18.classflow.core.designsystem.theme.*
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

sealed class UnifiedDeadline {
    data class TaskItem(val task: Task) : UnifiedDeadline()
    data class ExamItem(val exam: Exam) : UnifiedDeadline()

    val date: String?
        get() = when (this) {
            is TaskItem -> task.dueDate
            is ExamItem -> exam.examDate
        }

    val time: String?
        get() = when (this) {
            is TaskItem -> task.dueTime
            is ExamItem -> exam.examTime
        }

    val courseId: String?
        get() = when (this) {
            is TaskItem -> task.courseId
            is ExamItem -> exam.courseId
        }

    val isCompleted: Boolean
        get() = when (this) {
            is TaskItem -> task.status.equals("completed", ignoreCase = true)
            is ExamItem -> exam.isCompleted
        }

    val sortKey: String
        get() {
            val d = date ?: "9999-12-31"
            val t = time ?: "23:59"
            return "$d $t"
        }
}

fun formatDisplayDate(dateStr: String?): String {
    if (dateStr.isNullOrEmpty()) return ""
    return try {
        val date = LocalDate.parse(dateStr.trim())
        val today = LocalDate.now()
        if (date.year == today.year) {
            date.format(DateTimeFormatter.ofPattern("d MMM", Locale.US))
        } else {
            date.format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.US))
        }
    } catch (e: Exception) {
        dateStr
    }
}

fun calculateRelativeUrgency(dateStr: String?): Triple<String, Color, Long> {
    if (dateStr.isNullOrEmpty()) return Triple("No Date", TextMuted, 999L)
    return try {
        val targetDate = LocalDate.parse(dateStr.trim())
        val today = LocalDate.now()
        val days = ChronoUnit.DAYS.between(today, targetDate)
        when {
            days < 0 -> Triple("OVERDUE", NeonRed, days)
            days == 0L -> Triple("TODAY", NeonRed, days)
            days == 1L -> Triple("TOMORROW", NeonOrange, days)
            days in 2..3 -> Triple("IN $days DAYS", NeonOrange, days)
            days in 4..7 -> Triple("THIS WEEK", NeonPurple, days)
            else -> Triple("IN $days DAYS", WaterBlue, days)
        }
    } catch (e: Exception) {
        Triple(dateStr, WaterBlue, 999L)
    }
}

/**
 * Shared swipe-to-complete / swipe-to-delete container for task and exam deadline cards.
 */
@Composable
private fun DeadlineSwipeContainer(
    isCompleted: Boolean,
    onToggle: (() -> Unit)?,
    onDelete: (() -> Unit)?,
    modifier: Modifier = Modifier,
    content: @Composable (hazeEnabled: Boolean) -> Unit
) {
    if (onToggle == null && onDelete == null) {
        Box(modifier = modifier.fillMaxWidth()) {
            content(true)
        }
        return
    }

    val haptic = LocalHapticFeedback.current
    val currentOnToggle by rememberUpdatedState(onToggle)
    val currentOnDelete by rememberUpdatedState(onDelete)

    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { dismissValue ->
            when (dismissValue) {
                SwipeToDismissBoxValue.StartToEnd -> {
                    currentOnToggle?.let { toggle ->
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        toggle()
                    }
                    false
                }
                SwipeToDismissBoxValue.EndToStart -> {
                    currentOnDelete?.let { delete ->
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        delete()
                    }
                    false
                }
                SwipeToDismissBoxValue.Settled -> false
            }
        }
    )

    val isDark = ThemeState.isDark

    SwipeToDismissBox(
        state = dismissState,
        enableDismissFromStartToEnd = onToggle != null,
        enableDismissFromEndToStart = onDelete != null,
        backgroundContent = {
            val direction = dismissState.dismissDirection
            val progress = dismissState.progress
            val isStartToEnd = direction == SwipeToDismissBoxValue.StartToEnd
            val isEndToStart = direction == SwipeToDismissBoxValue.EndToStart

            val bgShape = RoundedCornerShape(26.dp)

            val backgroundBrush = when {
                isStartToEnd -> Brush.horizontalGradient(
                    colors = listOf(
                        NeonGreen.copy(alpha = if (isDark) 0.24f else 0.18f),
                        NeonGreen.copy(alpha = if (isDark) 0.08f else 0.04f),
                        Color.Transparent
                    )
                )
                isEndToStart -> Brush.horizontalGradient(
                    colors = listOf(
                        Color.Transparent,
                        NeonRed.copy(alpha = if (isDark) 0.08f else 0.04f),
                        NeonRed.copy(alpha = if (isDark) 0.24f else 0.18f)
                    )
                )
                else -> Brush.linearGradient(listOf(Color.Transparent, Color.Transparent))
            }
            val borderColor = when {
                isStartToEnd -> NeonGreen.copy(alpha = (0.45f * progress).coerceIn(0f, 0.45f))
                isEndToStart -> NeonRed.copy(alpha = (0.45f * progress).coerceIn(0f, 0.45f))
                else -> Color.Transparent
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(bgShape)
                    .background(backgroundBrush)
                    .border(1.dp, borderColor, bgShape)
            ) {
                if (isStartToEnd) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(start = 18.dp)
                            .graphicsLayer {
                                alpha = (progress * 1.6f).coerceIn(0f, 1f)
                                scaleX = (0.75f + 0.25f * progress).coerceIn(0.75f, 1f)
                                scaleY = (0.75f + 0.25f * progress).coerceIn(0.75f, 1f)
                            }
                            .clip(CircleShape)
                            .background(NeonGreen.copy(alpha = if (isDark) 0.25f else 0.18f))
                            .border(1.2.dp, NeonGreen.copy(alpha = 0.55f), CircleShape)
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Icon(
                            imageVector = if (isCompleted) Icons.AutoMirrored.Filled.Undo else Icons.Default.Check,
                            contentDescription = null,
                            tint = NeonGreen,
                            modifier = Modifier.size(17.dp)
                        )
                        Text(
                            text = if (isCompleted) "REVERT" else "COMPLETED",
                            color = NeonGreen,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                } else if (isEndToStart) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 18.dp)
                            .graphicsLayer {
                                alpha = (progress * 1.6f).coerceIn(0f, 1f)
                                scaleX = (0.75f + 0.25f * progress).coerceIn(0.75f, 1f)
                                scaleY = (0.75f + 0.25f * progress).coerceIn(0.75f, 1f)
                            }
                            .clip(CircleShape)
                            .background(NeonRed.copy(alpha = if (isDark) 0.25f else 0.18f))
                            .border(1.2.dp, NeonRed.copy(alpha = 0.55f), CircleShape)
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Text(
                            text = "DELETE",
                            color = NeonRed,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = null,
                            tint = NeonRed,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
            }
        },
        modifier = modifier.fillMaxWidth()
    ) {
        content(dismissState.progress == 0f)
    }
}

/**
 * TaskCard — Rich Liquid Glass card for an assignment/task with completion badge and context menu actions.
 */
@Composable
fun TaskCard(
    task: Task,
    courses: List<Course>,
    modifier: Modifier = Modifier,
    onToggle: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    onClickWithBounds: ((Rect) -> Unit)? = null
) {
    val associatedCourse = courses.find { it.id == task.courseId }
    val courseColor = remember(associatedCourse?.color) {
        parseCourseColorSafe(associatedCourse?.color, fallback = WaterBlue)
    }

    val isCompleted = task.status.equals("completed", ignoreCase = true)
    val (urgencyLabel, urgencyColor, daysLeft) = remember(task.dueDate) {
        calculateRelativeUrgency(task.dueDate)
    }
    val isOverdue = !isCompleted && daysLeft < 0

    val haptic = LocalHapticFeedback.current
    var cardBounds by remember(task.id) { mutableStateOf(Rect.Zero) }

    DeadlineSwipeContainer(
        isCompleted = isCompleted,
        onToggle = onToggle,
        onDelete = onDelete,
        modifier = modifier
    ) { hazeEnabled ->
        LiquidCard(
            modifier = Modifier
                .fillMaxWidth()
                .onGloballyPositioned { coordinates ->
                    cardBounds = coordinates.boundsInRoot()
                },
            glowColor = if (isOverdue) NeonRed else if (!isCompleted) courseColor else Color.Transparent,
            hazeEnabled = hazeEnabled,
            onClick = {
                if (onClickWithBounds != null) {
                    onClickWithBounds(cardBounds)
                } else {
                    onClick?.invoke()
                }
            }
        ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(11.dp)
        ) {
            // Interactive iOS Reminders style circular checkbox
            val checkAnim by animateFloatAsState(
                targetValue = if (isCompleted) 1f else 0f,
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                label = "task_check"
            )

            Box(
                modifier = Modifier
                    .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                    .clip(CircleShape)
                    .clickable(enabled = onToggle != null) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onToggle?.invoke()
                    },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(
                            if (isCompleted) NeonGreen
                            else Color.Transparent
                        )
                        .border(
                            width = if (isCompleted) 0.dp else 1.8.dp,
                            color = if (isCompleted) Color.Transparent
                                    else if (isOverdue) NeonRed.copy(alpha = 0.8f)
                                    else courseColor.copy(alpha = 0.6f),
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (isCompleted || checkAnim > 0.05f) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = if (isCompleted) "Completed" else "Mark Complete",
                            tint = Color.White,
                            modifier = Modifier
                                .size(14.dp)
                                .graphicsLayer {
                                    scaleX = checkAnim
                                    scaleY = checkAnim
                                    alpha = checkAnim
                                }
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Row 1: Title + Urgency Pill or Completed Badge
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = task.title,
                        color = if (isCompleted) TextMuted else TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        textDecoration = if (isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp)
                    )

                    if (isCompleted) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(NeonGreen.copy(alpha = 0.15f))
                                .border(1.dp, NeonGreen.copy(alpha = 0.35f), CircleShape)
                            .padding(horizontal = 9.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = "COMPLETED",
                            color = NeonGreen,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                } else if (!task.dueDate.isNullOrEmpty()) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(urgencyColor.copy(alpha = 0.15f))
                            .border(1.dp, urgencyColor.copy(alpha = 0.35f), CircleShape)
                            .padding(horizontal = 9.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = urgencyLabel,
                            color = urgencyColor,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Row 2: Course Tag + Date & Time Metadata
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (associatedCourse != null) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(courseColor.copy(alpha = 0.15f))
                            .border(0.8.dp, courseColor.copy(alpha = 0.35f), CircleShape)
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = associatedCourse.shortName.ifEmpty { associatedCourse.name },
                            color = courseColor,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                if (!task.dueDate.isNullOrEmpty()) {
                    val formattedDate = formatDisplayDate(task.dueDate)
                    val timePart = if (!task.dueTime.isNullOrEmpty()) " • ${task.dueTime}" else ""
                    Text(
                        text = "$formattedDate$timePart",
                        color = TextSecondary,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            // Optional description if provided
            if (!task.description.isNullOrBlank()) {
                Text(
                    text = task.description,
                    color = TextMuted,
                    fontSize = 11.5.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
    }
    }
}

/**
 * ExamDeadlineCard — Rich Liquid Glass card for exams/midterms with course styling & date count.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExamDeadlineCard(
    exam: Exam,
    courses: List<Course>,
    onToggle: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    onClickWithBounds: ((Rect) -> Unit)? = null
) {
    val associatedCourse = courses.find { it.id == exam.courseId }
    val courseColor = remember(associatedCourse?.color) {
        parseCourseColorSafe(associatedCourse?.color, fallback = NeonOrange)
    }

    val (urgencyLabel, urgencyColor, daysLeft) = remember(exam.examDate) {
        calculateRelativeUrgency(exam.examDate)
    }
    val isOverdue = !exam.isCompleted && daysLeft < 0
    var cardBounds by remember(exam.id) { mutableStateOf(Rect.Zero) }

    val haptic = LocalHapticFeedback.current

    DeadlineSwipeContainer(
        isCompleted = exam.isCompleted,
        onToggle = onToggle,
        onDelete = onDelete,
        modifier = modifier
    ) { hazeEnabled ->
        LiquidCard(
            modifier = Modifier
                .fillMaxWidth()
                .onGloballyPositioned { coordinates ->
                    cardBounds = coordinates.boundsInRoot()
                },
            glowColor = if (isOverdue) NeonRed else if (!exam.isCompleted) NeonOrange else Color.Transparent,
            hazeEnabled = hazeEnabled,
            onClick = {
                if (onClickWithBounds != null) {
                    onClickWithBounds(cardBounds)
                } else {
                    onClick?.invoke()
                }
            }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Interactive Checkbox / Status
                Box(
                    modifier = Modifier
                        .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                        .clip(CircleShape)
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onToggle()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(
                                if (exam.isCompleted) NeonGreen.copy(alpha = 0.22f)
                                else NeonOrange.copy(alpha = 0.18f)
                            )
                            .border(
                                1.2.dp,
                                if (exam.isCompleted) NeonGreen else NeonOrange.copy(alpha = 0.60f),
                                CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (exam.isCompleted) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = "Completed",
                                tint = NeonGreen,
                                modifier = Modifier.size(15.dp)
                            )
                        } else {
                            Text("📝", fontSize = 12.sp)
                        }
                    }
                }

                // Main Details Column
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    // Row 1: Title + Urgency Pill
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = exam.title,
                            color = if (exam.isCompleted) TextMuted else TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            textDecoration = if (exam.isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp)
                        )

                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(urgencyColor.copy(alpha = 0.18f))
                                .border(1.dp, urgencyColor.copy(alpha = 0.40f), CircleShape)
                                .padding(horizontal = 9.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = urgencyLabel,
                                color = urgencyColor,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    // Row 2: Course Tag + Exam Type + Date & Time
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (associatedCourse != null) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(courseColor.copy(alpha = 0.15f))
                                    .border(0.8.dp, courseColor.copy(alpha = 0.35f), CircleShape)
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = associatedCourse.shortName.ifEmpty { associatedCourse.name },
                                    color = courseColor,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(NeonOrange.copy(alpha = 0.15f))
                                .border(0.8.dp, NeonOrange.copy(alpha = 0.35f), CircleShape)
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = exam.examType.uppercase(Locale.ROOT),
                                color = NeonOrange,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        val formattedDate = formatDisplayDate(exam.examDate)
                        val timePart = if (exam.examTime.isNotEmpty()) " • ${exam.examTime}" else ""
                        Text(
                            text = "$formattedDate$timePart",
                            color = TextSecondary,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    // Row 3: Location / Room if provided
                    if (!exam.location.isNullOrBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.LocationOn,
                                contentDescription = null,
                                tint = TextMuted,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = exam.location,
                                color = TextMuted,
                                fontSize = 11.5.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * ExamDetailsLiquidDialog — View & manage an individual exam.
 */
@Composable
fun ExamDetailsLiquidDialog(
    exam: Exam,
    courses: List<Course>,
    onDismissRequest: () -> Unit,
    onToggleCompleted: () -> Unit,
    onDelete: () -> Unit
) {
    val associatedCourse = courses.find { it.id == exam.courseId }
    val isDark = ThemeState.isDark

    LiquidDialog(
        visible = true,
        onDismissRequest = onDismissRequest,
        title = "Exam Details",
        cornerRadius = 32.dp,
        showDragHandle = true,
        containerColor = liquidIosSheetBackground(),
        solidContainer = true,
        avoidNavBar = true
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = exam.title,
                    color = TextPrimary,
                    fontSize = 16.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(NeonOrange.copy(alpha = 0.18f))
                        .border(1.dp, NeonOrange.copy(alpha = 0.40f), CircleShape)
                        .padding(horizontal = 9.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = exam.examType.uppercase(Locale.ROOT),
                        color = NeonOrange,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (associatedCourse != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    IosIconBadge(icon = Icons.Default.Book, size = 26.dp, iconSize = 13.dp)
                    Text(
                        text = associatedCourse.name,
                        color = TextSecondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                IosIconBadge(icon = Icons.Default.CalendarToday, size = 26.dp, iconSize = 13.dp)
                Text(
                    text = "${formatDisplayDate(exam.examDate)} • ${exam.examTime}",
                    color = TextSecondary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            if (!exam.location.isNullOrBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    IosIconBadge(icon = Icons.Default.LocationOn, size = 26.dp, iconSize = 13.dp)
                    Text(
                        text = exam.location,
                        color = TextSecondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            if (!exam.notes.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (isDark) Color.White.copy(alpha = 0.05f) else Color.Black.copy(alpha = 0.03f))
                        .padding(12.dp)
                ) {
                    Text(
                        text = exam.notes,
                        color = TextPrimary,
                        fontSize = 13.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LiquidDialogButton(
                    text = "Delete",
                    onClick = {
                        onDelete()
                        onDismissRequest()
                    },
                    isDestructive = true,
                    modifier = Modifier.weight(1f)
                )
                LiquidDialogButton(
                    text = if (exam.isCompleted) "Mark Pending" else "Mark Completed",
                    onClick = {
                        onToggleCompleted()
                        onDismissRequest()
                    },
                    isPrimary = true,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}
