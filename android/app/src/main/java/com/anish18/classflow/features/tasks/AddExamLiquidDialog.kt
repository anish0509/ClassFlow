package com.anish18.classflow.features.tasks

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.anish18.classflow.core.data.model.Course
import com.anish18.classflow.core.data.model.Exam
import com.anish18.classflow.core.designsystem.components.LiquidDeleteConfirmationDialog
import com.anish18.classflow.core.designsystem.components.LiquidDialog
import com.anish18.classflow.core.designsystem.components.LiquidFormDestructiveRow
import com.anish18.classflow.core.designsystem.components.LiquidFormDivider
import com.anish18.classflow.core.designsystem.components.LiquidFormPickerRow
import com.anish18.classflow.core.designsystem.components.LiquidFormScheduleValueRow
import com.anish18.classflow.core.designsystem.components.LiquidFormSection
import com.anish18.classflow.core.designsystem.components.LiquidFormTextRow
import com.anish18.classflow.core.designsystem.components.LiquidSheetTopBar
import com.anish18.classflow.core.designsystem.components.LocalBackdrop
import com.anish18.classflow.core.designsystem.components.LocalLiquidDialogDismiss
import com.anish18.classflow.core.designsystem.components.WheelDatePickerInline
import com.anish18.classflow.core.designsystem.components.WheelTimePickerInline
import com.anish18.classflow.core.designsystem.components.parseCourseColorSafe
import com.anish18.classflow.core.designsystem.glass.backdrop.Backdrop
import com.anish18.classflow.core.designsystem.theme.NeonPink
import com.anish18.classflow.core.designsystem.theme.TextSecondary
import com.anish18.classflow.core.designsystem.theme.WaterBlue
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * 1:1 iOS AddExamDialog / EditExamDialog modal form sheet.
 */
@Composable
fun AddExamLiquidDialog(
    visible: Boolean,
    courses: List<Course>,
    onDismissRequest: () -> Unit,
    onAddExam: (
        title: String,
        examType: String,
        courseId: String?,
        examDate: String,
        examTime: String,
        location: String?,
        notes: String?
    ) -> Unit,
    initialCourseId: String? = null,
    examToEdit: Exam? = null,
    onUpdateExam: ((Exam) -> Unit)? = null,
    onDeleteExam: ((Exam) -> Unit)? = null,
    anchorBounds: Rect? = null,
    backdrop: Backdrop = LocalBackdrop.current
) {
    if (!visible) return

    var title by remember(visible, examToEdit) { mutableStateOf(examToEdit?.title ?: "") }
    var examType by remember(visible, examToEdit) { mutableStateOf(examToEdit?.examType ?: "Midterm") }
    var selectedCourseId by remember(visible, examToEdit, initialCourseId, courses) {
        mutableStateOf(
            if (examToEdit != null) examToEdit.courseId
            else (initialCourseId ?: courses.firstOrNull()?.id)
        )
    }
    var selectedDate by remember(visible, examToEdit) {
        mutableStateOf(
            examToEdit?.examDate?.let {
                try { LocalDate.parse(it) } catch (_: Exception) { LocalDate.now().plusDays(7) }
            } ?: LocalDate.now().plusDays(7)
        )
    }
    val initialTime = remember(visible, examToEdit) {
        val raw = examToEdit?.examTime ?: "10:00"
        val parts = raw.trim().split(":")
        val h = parts.getOrNull(0)?.toIntOrNull() ?: 10
        val m = parts.getOrNull(1)?.filter { it.isDigit() }?.toIntOrNull() ?: 0
        h to m
    }
    var examHour by remember(visible, examToEdit) { mutableIntStateOf(initialTime.first) }
    var examMinute by remember(visible, examToEdit) { mutableIntStateOf(initialTime.second) }
    var examRoom by remember(visible, examToEdit) { mutableStateOf(examToEdit?.location ?: "") }
    var examNotes by remember(visible, examToEdit) { mutableStateOf(examToEdit?.notes ?: "") }
    var reminderMinutesBefore by remember(visible, examToEdit) {
        mutableIntStateOf(examToEdit?.reminderMinutesBefore ?: 60)
    }

    var showCourseMenu by remember { mutableStateOf(false) }
    var showTypeMenu by remember { mutableStateOf(false) }
    var showReminderMenu by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val examTypes = remember { listOf("Quiz", "Midterm", "Final", "Practical", "Viva") }
    val reminderOptions = remember {
        listOf(
            15 to "15 min before",
            30 to "30 min before",
            60 to "1 hour before",
            120 to "2 hours before",
            1440 to "1 day before"
        )
    }
    val dateFormatter = remember { DateTimeFormatter.ofPattern("EEE, d MMM yyyy", Locale.US) }
    val selectedCourse = remember(selectedCourseId, courses) { courses.find { it.id == selectedCourseId } }
    val courseLabel = selectedCourse?.let { "${it.shortName}: ${it.name}" } ?: "General / None"
    val reminderLabel = reminderOptions.find { it.first == reminderMinutesBefore }?.second ?: "1 hour before"
    val canSave = title.trim().isNotEmpty()

    LiquidDialog(
        visible = true,
        title = null,
        onDismissRequest = onDismissRequest,
        anchorBounds = anchorBounds,
        dialogHeight = null,
        avoidNavBar = true,
        backdrop = backdrop
    ) {
        val dismissDialog = LocalLiquidDialogDismiss.current

        val performSave = {
            if (canSave) {
                val timeStr = String.format(Locale.US, "%02d:%02d", examHour, examMinute)
                val cleanTitle = title.trim()
                val cleanRoom = examRoom.trim().ifEmpty { null }
                val cleanNotes = examNotes.trim().ifEmpty { null }
                if (examToEdit != null && onUpdateExam != null) {
                    onUpdateExam(
                        examToEdit.copy(
                            courseId = selectedCourseId,
                            title = cleanTitle,
                            examType = examType,
                            examDate = selectedDate.toString(),
                            examTime = timeStr,
                            location = cleanRoom,
                            notes = cleanNotes,
                            reminderMinutesBefore = reminderMinutesBefore
                        )
                    )
                } else {
                    onAddExam(
                        cleanTitle,
                        examType,
                        selectedCourseId,
                        selectedDate.toString(),
                        timeStr,
                        cleanRoom,
                        cleanNotes
                    )
                }
                dismissDialog()
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .wrapContentHeight()
                .navigationBarsPadding()
        ) {
            LiquidSheetTopBar(
                title = if (examToEdit != null) "Edit Exam" else "Add Exam",
                onCancel = dismissDialog,
                onConfirm = performSave,
                canConfirm = canSave
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                LiquidFormSection(header = "Exam Information") {
                    LiquidFormTextRow(
                        value = title,
                        onValueChange = { title = it },
                        placeholder = "Exam Title (e.g. Midterm 1)"
                    )

                    LiquidFormDivider()
                    LiquidFormPickerRow(
                        title = "Course",
                        valueText = courseLabel,
                        leadingDotColor = selectedCourse?.let { parseCourseColorSafe(it.color) },
                        accentColor = if (selectedCourse != null) WaterBlue else TextSecondary,
                        dropdownExpanded = showCourseMenu,
                        onClick = { showCourseMenu = true },
                        onDismissDropdown = { showCourseMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("General / None") },
                            trailingIcon = {
                                if (selectedCourseId == null) Icon(Icons.Default.Check, null, tint = WaterBlue)
                            },
                            onClick = {
                                selectedCourseId = null
                                showCourseMenu = false
                            }
                        )
                        if (courses.isNotEmpty()) {
                            HorizontalDivider()
                        }
                        courses.forEach { course ->
                            DropdownMenuItem(
                                text = {
                                    Text("${course.shortName}: ${course.name}", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                },
                                trailingIcon = {
                                    if (selectedCourseId == course.id) Icon(Icons.Default.Check, null, tint = WaterBlue)
                                },
                                onClick = {
                                    selectedCourseId = course.id
                                    showCourseMenu = false
                                }
                            )
                        }
                    }

                    LiquidFormDivider()
                    LiquidFormPickerRow(
                        title = "Exam Type",
                        valueText = examType,
                        accentColor = NeonPink,
                        dropdownExpanded = showTypeMenu,
                        onClick = { showTypeMenu = true },
                        onDismissDropdown = { showTypeMenu = false }
                    ) {
                        examTypes.forEach { type ->
                            DropdownMenuItem(
                                text = { Text(type) },
                                trailingIcon = {
                                    if (examType == type) Icon(Icons.Default.Check, null, tint = WaterBlue)
                                },
                                onClick = {
                                    examType = type
                                    showTypeMenu = false
                                }
                            )
                        }
                    }
                }

                LiquidFormSection(header = "Schedule & Venue") {
                    LiquidFormScheduleValueRow(
                        title = "Date",
                        formattedValue = selectedDate.format(dateFormatter),
                        isExpanded = showDatePicker,
                        onClick = {
                            showDatePicker = !showDatePicker
                            showTimePicker = false
                        }
                    ) {
                        WheelDatePickerInline(
                            initialDate = selectedDate,
                            onDateChanged = { d -> selectedDate = d }
                        )
                    }

                    LiquidFormDivider()
                    LiquidFormScheduleValueRow(
                        title = "Time",
                        formattedValue = String.format(Locale.US, "%02d:%02d", examHour, examMinute),
                        isExpanded = showTimePicker,
                        onClick = {
                            showTimePicker = !showTimePicker
                            showDatePicker = false
                        }
                    ) {
                        WheelTimePickerInline(
                            initialHour = examHour,
                            initialMinute = examMinute,
                            onTimeChanged = { h, m ->
                                examHour = h
                                examMinute = m
                            }
                        )
                    }

                    LiquidFormDivider()
                    LiquidFormPickerRow(
                        title = "Reminder",
                        valueText = reminderLabel,
                        accentColor = WaterBlue,
                        dropdownExpanded = showReminderMenu,
                        onClick = { showReminderMenu = true },
                        onDismissDropdown = { showReminderMenu = false }
                    ) {
                        reminderOptions.forEach { (mins, label) ->
                            DropdownMenuItem(
                                text = { Text(label) },
                                trailingIcon = {
                                    if (reminderMinutesBefore == mins) Icon(Icons.Default.Check, null, tint = WaterBlue)
                                },
                                onClick = {
                                    reminderMinutesBefore = mins
                                    showReminderMenu = false
                                }
                            )
                        }
                    }

                    LiquidFormDivider()
                    LiquidFormTextRow(
                        value = examRoom,
                        onValueChange = { examRoom = it },
                        placeholder = "Venue / Room (e.g. Auditorium Hall 2)"
                    )
                }

                LiquidFormSection(header = "Syllabus & Notes") {
                    LiquidFormTextRow(
                        value = examNotes,
                        onValueChange = { examNotes = it },
                        placeholder = "Syllabus topics or instructions",
                        singleLine = false,
                        minLines = 2,
                        maxLines = 4
                    )
                }

                if (examToEdit != null && onDeleteExam != null) {
                    LiquidFormSection {
                        LiquidFormDestructiveRow(
                            text = "Delete Exam",
                            icon = Icons.Default.Delete,
                            onClick = { showDeleteConfirm = true }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
            }
        }
    }

    if (showDeleteConfirm && examToEdit != null && onDeleteExam != null) {
        LiquidDeleteConfirmationDialog(
            title = "Delete Exam?",
            message = "Remove \"${examToEdit.title}\" from your schedule?",
            onDismiss = { showDeleteConfirm = false },
            onConfirm = {
                showDeleteConfirm = false
                onDeleteExam(examToEdit)
                onDismissRequest()
            }
        )
    }
}
