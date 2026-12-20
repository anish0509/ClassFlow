package com.anish18.classflow.features.tasks

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.dp
import com.anish18.classflow.core.data.model.Course
import com.anish18.classflow.core.data.model.Exam
import com.anish18.classflow.core.designsystem.components.IosLiquidDropdownMenu
import com.anish18.classflow.core.designsystem.components.LiquidDeleteConfirmationDialog
import com.anish18.classflow.core.designsystem.components.LiquidDialog
import com.anish18.classflow.core.designsystem.components.LiquidFormDestructiveRow
import com.anish18.classflow.core.designsystem.components.LiquidFormDivider
import com.anish18.classflow.core.designsystem.components.LiquidFormPickerPillContent
import com.anish18.classflow.core.designsystem.components.LiquidFormPickerRow
import com.anish18.classflow.core.designsystem.components.LiquidFormScheduleValueRow
import com.anish18.classflow.core.designsystem.components.LiquidFormSection
import com.anish18.classflow.core.designsystem.components.LiquidFormTextRow
import com.anish18.classflow.core.designsystem.components.LiquidSheetTopBar
import com.anish18.classflow.core.designsystem.components.LocalBackdrop
import com.anish18.classflow.core.designsystem.components.LocalLiquidDialogDismiss
import com.anish18.classflow.core.designsystem.components.LocalLiquidGlassBackdrop
import com.anish18.classflow.core.designsystem.components.WheelDatePickerInline
import com.anish18.classflow.core.designsystem.components.WheelTimePickerInline
import com.anish18.classflow.core.designsystem.components.liquidFormPickerBorderColor
import com.anish18.classflow.core.designsystem.components.liquidFormPickerSurfaceColor
import com.anish18.classflow.core.designsystem.components.liquidIosSheetBackground
import com.anish18.classflow.core.designsystem.components.parseCourseColorSafe
import com.anish18.classflow.core.designsystem.components.parseMinutesFromTimeString
import com.anish18.classflow.core.designsystem.components.toLiquidGlassBackdrop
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
        notes: String?,
        reminderMinutesBefore: Int
    ) -> Unit,
    initialCourseId: String? = null,
    examToEdit: Exam? = null,
    onUpdateExam: ((Exam) -> Unit)? = null,
    onDeleteExam: ((Exam) -> Unit)? = null,
    anchorBounds: Rect? = null,
    backdrop: Backdrop = LocalBackdrop.current
) {
    var title by remember { mutableStateOf(examToEdit?.title ?: "") }
    var examType by remember { mutableStateOf(examToEdit?.examType ?: "Midterm") }
    var selectedCourseId by remember {
        mutableStateOf(
            if (examToEdit != null) examToEdit.courseId
            else (initialCourseId ?: courses.firstOrNull()?.id)
        )
    }
    var selectedDate by remember {
        mutableStateOf(
            examToEdit?.examDate?.let {
                try { LocalDate.parse(it) } catch (_: Exception) { LocalDate.now().plusDays(7) }
            } ?: LocalDate.now().plusDays(7)
        )
    }
    var examHour by remember { mutableIntStateOf(10) }
    var examMinute by remember { mutableIntStateOf(0) }
    var examRoom by remember { mutableStateOf(examToEdit?.location ?: "") }
    var examNotes by remember { mutableStateOf(examToEdit?.notes ?: "") }
    var reminderMinutesBefore by remember {
        mutableIntStateOf(examToEdit?.reminderMinutesBefore ?: 60)
    }

    var showCourseMenu by remember { mutableStateOf(false) }
    var showTypeMenu by remember { mutableStateOf(false) }
    var showReminderMenu by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var courseAnchorBounds by remember { mutableStateOf<Rect?>(null) }
    var typeAnchorBounds by remember { mutableStateOf<Rect?>(null) }
    var reminderAnchorBounds by remember { mutableStateOf<Rect?>(null) }
    var isCourseOriginHidden by remember { mutableStateOf(false) }
    var isTypeOriginHidden by remember { mutableStateOf(false) }
    var isReminderOriginHidden by remember { mutableStateOf(false) }

    LaunchedEffect(visible, examToEdit, initialCourseId) {
        if (visible) {
            title = examToEdit?.title ?: ""
            examType = examToEdit?.examType ?: "Midterm"
            selectedCourseId = if (examToEdit != null) examToEdit.courseId
            else (initialCourseId ?: courses.firstOrNull()?.id)
            selectedDate = examToEdit?.examDate?.let {
                try { LocalDate.parse(it) } catch (_: Exception) { LocalDate.now().plusDays(7) }
            } ?: LocalDate.now().plusDays(7)
            val parsedMins = parseMinutesFromTimeString(examToEdit?.examTime)
            if (parsedMins != null) {
                examHour = (parsedMins / 60).coerceIn(0, 23)
                examMinute = (parsedMins % 60).coerceIn(0, 59)
            } else {
                examHour = 10
                examMinute = 0
            }
            examRoom = examToEdit?.location ?: ""
            examNotes = examToEdit?.notes ?: ""
            reminderMinutesBefore = examToEdit?.reminderMinutesBefore ?: 60
            showCourseMenu = false
            showTypeMenu = false
            showReminderMenu = false
            showDatePicker = false
            showTimePicker = false
            showDeleteConfirm = false
            isCourseOriginHidden = false
            isTypeOriginHidden = false
            isReminderOriginHidden = false
        }
    }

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
    val courseAccent = if (selectedCourse != null) WaterBlue else TextSecondary
    val courseDot = selectedCourse?.let { parseCourseColorSafe(it.color) }
    val courseMenuItems = remember(courses) {
        listOf<Pair<String?, String>>(null to "General / None") + courses.map { it.id to "${it.shortName}: ${it.name}" }
    }
    val courseDots = remember(courses) {
        courses.associate { it.id as String? to parseCourseColorSafe(it.color) }
    }
    val reminderLabel = reminderOptions.find { it.first == reminderMinutesBefore }?.second ?: "1 hour before"
    val canSave = title.trim().isNotEmpty()

    LiquidDialog(
        visible = visible,
        title = null,
        onDismissRequest = onDismissRequest,
        anchorBounds = anchorBounds,
        dialogHeight = 9999.dp,
        topGap = 10.dp,
        cornerRadius = 32.dp,
        avoidNavBar = true,
        showDragHandle = true,
        containerColor = liquidIosSheetBackground(),
        solidContainer = true,
        backdrop = backdrop,
        overlay = {
            val overlayBackdrop = LocalLiquidGlassBackdrop.current ?: backdrop.toLiquidGlassBackdrop()
            val courseSurface = liquidFormPickerSurfaceColor(courseAccent)
            val courseBorder = liquidFormPickerBorderColor(courseAccent)
            val typeSurface = liquidFormPickerSurfaceColor(NeonPink)
            val typeBorder = liquidFormPickerBorderColor(NeonPink)
            val reminderSurface = liquidFormPickerSurfaceColor(WaterBlue)
            val reminderBorder = liquidFormPickerBorderColor(WaterBlue)

            IosLiquidDropdownMenu(
                visible = showCourseMenu,
                onDismissRequest = { showCourseMenu = false },
                items = courseMenuItems,
                selectedItem = selectedCourseId,
                onItemSelected = { selectedCourseId = it },
                anchorBounds = courseAnchorBounds,
                backdrop = backdrop,
                liquidBackdrop = overlayBackdrop,
                accentColor = WaterBlue,
                width = 248.dp,
                cornerRadius = 30.dp,
                leadingDots = courseDots,
                dividerAfterIndices = if (courses.isNotEmpty()) setOf(0) else emptySet(),
                anchorSurfaceColor = courseSurface,
                anchorBorderColor = courseBorder,
                anchorContent = {
                    LiquidFormPickerPillContent(
                        valueText = courseLabel,
                        accentColor = courseAccent,
                        leadingDotColor = courseDot
                    )
                },
                onOriginVisibilityChanged = { isCourseOriginHidden = it },
                onDismissFinished = { isCourseOriginHidden = false }
            )

            IosLiquidDropdownMenu(
                visible = showTypeMenu,
                onDismissRequest = { showTypeMenu = false },
                items = examTypes.map { it to it },
                selectedItem = examType,
                onItemSelected = { examType = it },
                anchorBounds = typeAnchorBounds,
                backdrop = backdrop,
                liquidBackdrop = overlayBackdrop,
                accentColor = NeonPink,
                width = 186.dp,
                cornerRadius = 30.dp,
                anchorSurfaceColor = typeSurface,
                anchorBorderColor = typeBorder,
                anchorContent = {
                    LiquidFormPickerPillContent(
                        valueText = examType,
                        accentColor = NeonPink
                    )
                },
                onOriginVisibilityChanged = { isTypeOriginHidden = it },
                onDismissFinished = { isTypeOriginHidden = false }
            )

            IosLiquidDropdownMenu(
                visible = showReminderMenu,
                onDismissRequest = { showReminderMenu = false },
                items = reminderOptions,
                selectedItem = reminderMinutesBefore,
                onItemSelected = { reminderMinutesBefore = it },
                anchorBounds = reminderAnchorBounds,
                backdrop = backdrop,
                liquidBackdrop = overlayBackdrop,
                accentColor = WaterBlue,
                width = 204.dp,
                cornerRadius = 30.dp,
                anchorSurfaceColor = reminderSurface,
                anchorBorderColor = reminderBorder,
                anchorContent = {
                    LiquidFormPickerPillContent(
                        valueText = reminderLabel,
                        accentColor = WaterBlue
                    )
                },
                onOriginVisibilityChanged = { isReminderOriginHidden = it },
                onDismissFinished = { isReminderOriginHidden = false }
            )
        }
    ) {
        val dismissDialog = LocalLiquidDialogDismiss.current

        val performSave = {
            if (canSave) {
                val timeStr = String.format(Locale.US, "%02d:%02d", examHour.coerceIn(0, 23), examMinute.coerceIn(0, 59))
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
                        cleanNotes,
                        reminderMinutesBefore
                    )
                }
                dismissDialog()
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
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
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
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
                        leadingDotColor = courseDot,
                        accentColor = courseAccent,
                        pickerHidden = isCourseOriginHidden,
                        onPickerBoundsChanged = { courseAnchorBounds = it },
                        onClick = { showCourseMenu = true }
                    )

                    LiquidFormDivider()
                    LiquidFormPickerRow(
                        title = "Exam Type",
                        valueText = examType,
                        accentColor = NeonPink,
                        pickerHidden = isTypeOriginHidden,
                        onPickerBoundsChanged = { typeAnchorBounds = it },
                        onClick = { showTypeMenu = true }
                    )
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
                                examHour = h.coerceIn(0, 23)
                                examMinute = m.coerceIn(0, 59)
                            }
                        )
                    }

                    LiquidFormDivider()
                    LiquidFormPickerRow(
                        title = "Reminder",
                        valueText = reminderLabel,
                        accentColor = WaterBlue,
                        pickerHidden = isReminderOriginHidden,
                        onPickerBoundsChanged = { reminderAnchorBounds = it },
                        onClick = { showReminderMenu = true }
                    )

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
                            icon = Icons.Outlined.Delete,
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
