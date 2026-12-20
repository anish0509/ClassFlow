package com.anish18.classflow.core.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anish18.classflow.core.data.model.ClassSession
import com.anish18.classflow.core.data.model.Course
import com.anish18.classflow.core.data.model.isActiveOnDate
import com.anish18.classflow.core.designsystem.theme.InterFontFamily
import com.anish18.classflow.core.designsystem.theme.NeonPurple
import com.anish18.classflow.core.designsystem.theme.TextPrimary
import com.anish18.classflow.core.designsystem.theme.TextSecondary
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * 1:1 iOS ShiftClassDialog modal form sheet for rescheduling a single class occurrence.
 */
@Composable
fun ShiftClassLiquidDialog(
    visible: Boolean,
    classSession: ClassSession?,
    course: Course?,
    initialDate: LocalDate,
    onDismissRequest: () -> Unit,
    onConfirmShift: (newDate: LocalDate, startTime: String, endTime: String, room: String) -> Unit,
    existingClasses: List<ClassSession> = emptyList(),
    courses: List<Course> = emptyList(),
    isAlreadyShifted: Boolean = false,
    onRestoreOriginal: (() -> Unit)? = null
) {
    var cachedSession by remember { mutableStateOf(classSession) }
    SideEffect {
        if (classSession != null) {
            cachedSession = classSession
        }
    }
    val activeSession = cachedSession ?: return

    var shiftDate by remember(activeSession.id, initialDate) { mutableStateOf(initialDate) }
    var shiftRoom by rememberSaveable(activeSession.id, initialDate.toString()) { mutableStateOf(activeSession.room ?: "") }
    val startMinInitial = parseShiftMinutes(activeSession.startTime) ?: (9 * 60)
    val endMinInitial = parseShiftMinutes(activeSession.endTime) ?: (9 * 60 + 50)
    var shiftStartHour by remember(activeSession.id, initialDate) { mutableIntStateOf(startMinInitial / 60) }
    var shiftStartMinute by remember(activeSession.id, initialDate) { mutableIntStateOf(startMinInitial % 60) }
    var shiftEndHour by remember(activeSession.id, initialDate) { mutableIntStateOf(endMinInitial / 60) }
    var shiftEndMinute by remember(activeSession.id, initialDate) { mutableIntStateOf(endMinInitial % 60) }

    var showDatePicker by remember { mutableStateOf(false) }
    var showStartTimePicker by remember { mutableStateOf(false) }
    var showEndTimePicker by remember { mutableStateOf(false) }

    LaunchedEffect(visible, activeSession.id, initialDate) {
        if (visible) {
            showDatePicker = false
            showStartTimePicker = false
            showEndTimePicker = false
        }
    }

    val startMin = shiftStartHour * 60 + shiftStartMinute
    val endMin = shiftEndHour * 60 + shiftEndMinute
    val hasValidTimeRange = endMin > startMin

    val clashingSession = remember(existingClasses, activeSession.id, shiftDate, startMin, endMin, hasValidTimeRange) {
        if (!hasValidTimeRange) null
        else existingClasses.firstOrNull { other ->
            if (other.id == activeSession.id || !other.isActiveOnDate(shiftDate)) return@firstOrNull false
            val oStart = parseShiftMinutes(other.startTime) ?: return@firstOrNull false
            val oEnd = parseShiftMinutes(other.endTime) ?: return@firstOrNull false
            oStart < endMin && oEnd > startMin
        }
    }

    val recentRooms = remember(existingClasses, courses) {
        buildList {
            existingClasses.mapNotNull { it.room?.trim()?.takeIf { r -> r.isNotEmpty() } }.forEach { add(it) }
            courses.map { it.room.trim() }.filter { it.isNotEmpty() }.forEach { add(it) }
        }.distinct().take(6)
    }

    val defaultRoom = course?.room ?: ""
    val dateFormatter = remember { DateTimeFormatter.ofPattern("EEE, d MMM yyyy", Locale.US) }

    LiquidDialog(
        visible = visible && classSession != null,
        onDismissRequest = onDismissRequest,
        title = null,
        dialogHeight = Dp.Infinity,
        topGap = 10.dp,
        cornerRadius = 32.dp,
        avoidNavBar = true,
        showDragHandle = true,
        containerColor = liquidIosSheetBackground(),
        solidContainer = true
    ) {
        val dismissDialog = LocalLiquidDialogDismiss.current
        val haptic = LocalHapticFeedback.current
        val accentColor = parseCourseColorSafe(course?.color, NeonPurple)
        val groupedCardColor = liquidIosGroupedCardColor()

        val performConfirm = {
            if (hasValidTimeRange) {
                val start = String.format(Locale.US, "%02d:%02d", shiftStartHour, shiftStartMinute)
                val end = String.format(Locale.US, "%02d:%02d", shiftEndHour, shiftEndMinute)
                val resolvedRoom = shiftRoom.trim().ifEmpty { defaultRoom }
                onConfirmShift(shiftDate, start, end, resolvedRoom)
                dismissDialog()
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
        ) {
            LiquidSheetTopBar(
                title = "Shift Class",
                onCancel = dismissDialog,
                onConfirm = performConfirm,
                canConfirm = hasValidTimeRange,
                confirmText = "Confirm"
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                LiquidFormSection(
                    header = "Class to Reschedule",
                    containerColor = groupedCardColor
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(6.dp)
                                .height(38.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(accentColor)
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = course?.name ?: "Class Session",
                                color = TextPrimary,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = InterFontFamily
                            )
                            val code = course?.shortName?.takeIf { it.isNotBlank() } ?: ""
                            Text(
                                text = if (code.isNotEmpty()) {
                                    "$code • ${activeSession.startTime} – ${activeSession.endTime}"
                                } else {
                                    "${activeSession.startTime} – ${activeSession.endTime}"
                                },
                                color = TextSecondary,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Medium,
                                fontFamily = InterFontFamily
                            )
                        }
                    }
                }

                LiquidFormSection(
                    header = "New Schedule & Venue",
                    containerColor = groupedCardColor
                ) {
                    LiquidFormScheduleValueRow(
                        title = "New Date",
                        formattedValue = shiftDate.format(dateFormatter),
                        isExpanded = showDatePicker,
                        onClick = {
                            showDatePicker = !showDatePicker
                            showStartTimePicker = false
                            showEndTimePicker = false
                        }
                    ) {
                        WheelDatePickerInline(
                            initialDate = shiftDate,
                            onDateChanged = { d -> shiftDate = d }
                        )
                    }

                    LiquidFormDivider()
                    LiquidFormScheduleValueRow(
                        title = "Start Time",
                        formattedValue = String.format(Locale.US, "%02d:%02d", shiftStartHour, shiftStartMinute),
                        isExpanded = showStartTimePicker,
                        onClick = {
                            showStartTimePicker = !showStartTimePicker
                            showEndTimePicker = false
                            showDatePicker = false
                        }
                    ) {
                        WheelTimePickerInline(
                            initialHour = shiftStartHour,
                            initialMinute = shiftStartMinute,
                            onTimeChanged = { h, m ->
                                shiftStartHour = h
                                shiftStartMinute = m
                            }
                        )
                    }

                    LiquidFormDivider()
                    LiquidFormScheduleValueRow(
                        title = "End Time",
                        formattedValue = String.format(Locale.US, "%02d:%02d", shiftEndHour, shiftEndMinute),
                        isExpanded = showEndTimePicker,
                        onClick = {
                            showEndTimePicker = !showEndTimePicker
                            showStartTimePicker = false
                            showDatePicker = false
                        }
                    ) {
                        WheelTimePickerInline(
                            initialHour = shiftEndHour,
                            initialMinute = shiftEndMinute,
                            onTimeChanged = { h, m ->
                                shiftEndHour = h
                                shiftEndMinute = m
                            }
                        )
                    }

                    LiquidFormDivider()
                    LiquidFormTextRow(
                        value = shiftRoom,
                        onValueChange = { shiftRoom = it },
                        placeholder = if (defaultRoom.isNotEmpty()) {
                            "Room (Default: $defaultRoom)"
                        } else {
                            "Venue / Room (e.g., LH-101)"
                        }
                    )

                    if (recentRooms.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(start = 16.dp, end = 16.dp, bottom = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            recentRooms.forEach { recent ->
                                Box(
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .clip(CircleShape)
                                        .clickable {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            shiftRoom = recent
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(NeonPurple.copy(alpha = 0.16f))
                                            .padding(horizontal = 12.dp, vertical = 6.dp)
                                    ) {
                                        Text(
                                            text = recent,
                                            color = NeonPurple,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            fontFamily = InterFontFamily
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (!hasValidTimeRange) {
                    LiquidFormSection(containerColor = groupedCardColor) {
                        LiquidFormAlertRow(
                            message = "End time must be after start time.",
                            isError = true
                        )
                    }
                } else if (clashingSession != null) {
                    val clashCourse = courses.find { it.id == clashingSession.courseId }
                    LiquidFormSection(containerColor = groupedCardColor) {
                        LiquidFormAlertRow(
                            message = "Overlaps with ${clashCourse?.shortName ?: "existing class"} (${clashingSession.startTime}–${clashingSession.endTime}) on this date.",
                            isError = false
                        )
                    }
                }

                if (isAlreadyShifted && onRestoreOriginal != null) {
                    LiquidFormSection(containerColor = groupedCardColor) {
                        LiquidFormDestructiveRow(
                            text = "Restore Original Slot",
                            icon = Icons.Default.Replay,
                            onClick = {
                                onRestoreOriginal()
                                dismissDialog()
                            }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
            }
        }
    }
}

private fun parseShiftMinutes(raw: String): Int? {
    val parts = raw.trim().split(":")
    val hour = parts.getOrNull(0)?.toIntOrNull() ?: return null
    val min = parts.getOrNull(1)?.filter { it.isDigit() }?.toIntOrNull() ?: 0
    if (hour !in 0..23 || min !in 0..59) return null
    return hour * 60 + min
}
