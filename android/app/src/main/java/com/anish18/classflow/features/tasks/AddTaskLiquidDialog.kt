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
import com.anish18.classflow.core.data.model.Task
import com.anish18.classflow.core.designsystem.components.IosLiquidDropdownMenu
import com.anish18.classflow.core.designsystem.components.LiquidDialog
import com.anish18.classflow.core.designsystem.components.LiquidFormDivider
import com.anish18.classflow.core.designsystem.components.LiquidFormPickerPillContent
import com.anish18.classflow.core.designsystem.components.LiquidFormPickerRow
import com.anish18.classflow.core.designsystem.components.LiquidFormScheduleValueRow
import com.anish18.classflow.core.designsystem.components.LiquidFormSection
import com.anish18.classflow.core.designsystem.components.LiquidFormTextRow
import com.anish18.classflow.core.designsystem.components.LiquidFormToggleRow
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
import com.anish18.classflow.core.designsystem.theme.NeonGreen
import com.anish18.classflow.core.designsystem.theme.NeonOrange
import com.anish18.classflow.core.designsystem.theme.NeonRed
import com.anish18.classflow.core.designsystem.theme.TextSecondary
import com.anish18.classflow.core.designsystem.theme.WaterBlue
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * 1:1 iOS AddTaskDialog / EditTaskDialog modal form sheet.
 */
@Composable
fun AddTaskLiquidDialog(
    visible: Boolean,
    courses: List<Course>,
    onDismissRequest: () -> Unit,
    onAddTask: (title: String, description: String?, courseId: String?, dueDate: String?, dueTime: String?) -> Unit,
    initialCourseId: String? = null,
    preselectedCourseId: String? = null,
    anchorBounds: Rect? = null,
    backdrop: Backdrop = LocalBackdrop.current,
    taskToEdit: Task? = null,
    onUpdateTask: ((task: Task, title: String, description: String?, courseId: String?, dueDate: String?, dueTime: String?) -> Unit)? = null,
    onSubmitTaskWithPriority: ((title: String, description: String?, courseId: String?, dueDate: String?, dueTime: String?, priority: String) -> Unit)? = null,
    onUpdateTaskWithPriority: ((task: Task, title: String, description: String?, courseId: String?, dueDate: String?, dueTime: String?, priority: String) -> Unit)? = null
) {
    val resolvedCourseId = initialCourseId ?: preselectedCourseId

    var title by remember { mutableStateOf(taskToEdit?.title ?: "") }
    var description by remember { mutableStateOf(taskToEdit?.description ?: "") }
    var selectedCourseId by remember { mutableStateOf(taskToEdit?.courseId ?: resolvedCourseId) }
    var selectedPriority by remember { mutableStateOf((taskToEdit?.priority ?: "medium").lowercase(Locale.US)) }
    var selectedDate by remember {
        mutableStateOf(
            taskToEdit?.dueDate?.let {
                try { LocalDate.parse(it) } catch (_: Exception) { LocalDate.now() }
            } ?: LocalDate.now()
        )
    }
    var hasDueTime by remember {
        mutableStateOf(taskToEdit == null || !taskToEdit.dueTime.isNullOrBlank())
    }
    var dueHour by remember { mutableIntStateOf(18) }
    var dueMinute by remember { mutableIntStateOf(0) }

    var showPriorityMenu by remember { mutableStateOf(false) }
    var showCourseMenu by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var priorityAnchorBounds by remember { mutableStateOf<Rect?>(null) }
    var courseAnchorBounds by remember { mutableStateOf<Rect?>(null) }
    var isPriorityOriginHidden by remember { mutableStateOf(false) }
    var isCourseOriginHidden by remember { mutableStateOf(false) }

    LaunchedEffect(visible, taskToEdit, resolvedCourseId) {
        if (visible) {
            title = taskToEdit?.title ?: ""
            description = taskToEdit?.description ?: ""
            selectedCourseId = taskToEdit?.courseId ?: resolvedCourseId
            selectedPriority = (taskToEdit?.priority ?: "medium").lowercase(Locale.US)
            selectedDate = taskToEdit?.dueDate?.let {
                try { LocalDate.parse(it) } catch (_: Exception) { LocalDate.now() }
            } ?: LocalDate.now()
            hasDueTime = taskToEdit == null || !taskToEdit.dueTime.isNullOrBlank()
            val parsedMins = parseMinutesFromTimeString(taskToEdit?.dueTime)
            if (parsedMins != null) {
                dueHour = (parsedMins / 60).coerceIn(0, 23)
                dueMinute = (parsedMins % 60).coerceIn(0, 59)
            } else {
                dueHour = 18
                dueMinute = 0
            }
            showPriorityMenu = false
            showCourseMenu = false
            showDatePicker = false
            showTimePicker = false
            isPriorityOriginHidden = false
            isCourseOriginHidden = false
        }
    }

    val priorityOptions = remember { listOf("low" to "Low", "medium" to "Medium", "high" to "High") }
    val priorityDots = remember { mapOf("low" to NeonGreen, "medium" to NeonOrange, "high" to NeonRed) }
    val dateFormatter = remember { DateTimeFormatter.ofPattern("d MMM yyyy", Locale.US) }
    val timeFormatter = remember { DateTimeFormatter.ofPattern("h:mm a", Locale.US) }
    val priorityLabel = priorityOptions.find { it.first == selectedPriority }?.second ?: "Medium"
    val priorityTint = when (selectedPriority) {
        "high" -> NeonRed
        "low" -> NeonGreen
        else -> NeonOrange
    }
    val selectedCourse = remember(selectedCourseId, courses) { courses.find { it.id == selectedCourseId } }
    val courseLabel = selectedCourse?.let { "${it.shortName} - ${it.name}" } ?: "None"
    val courseAccent = if (selectedCourse != null) WaterBlue else TextSecondary
    val courseDot = selectedCourse?.let { parseCourseColorSafe(it.color) }
    val courseMenuItems = remember(courses) {
        listOf<Pair<String?, String>>(null to "None") + courses.map { it.id to "${it.shortName} - ${it.name}" }
    }
    val courseDots = remember(courses) {
        courses.associate { it.id as String? to parseCourseColorSafe(it.color) }
    }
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
            val prioritySurface = liquidFormPickerSurfaceColor(priorityTint)
            val priorityBorder = liquidFormPickerBorderColor(priorityTint)
            val courseSurface = liquidFormPickerSurfaceColor(courseAccent)
            val courseBorder = liquidFormPickerBorderColor(courseAccent)

            IosLiquidDropdownMenu(
                visible = showPriorityMenu,
                onDismissRequest = { showPriorityMenu = false },
                items = priorityOptions,
                selectedItem = selectedPriority,
                onItemSelected = { selectedPriority = it },
                anchorBounds = priorityAnchorBounds,
                backdrop = backdrop,
                liquidBackdrop = overlayBackdrop,
                accentColor = priorityTint,
                width = 186.dp,
                cornerRadius = 30.dp,
                leadingDots = priorityDots,
                anchorSurfaceColor = prioritySurface,
                anchorBorderColor = priorityBorder,
                anchorContent = {
                    LiquidFormPickerPillContent(
                        valueText = priorityLabel,
                        accentColor = priorityTint,
                        leadingDotColor = priorityTint,
                        inlineStyle = true
                    )
                },
                onOriginVisibilityChanged = { isPriorityOriginHidden = it },
                onDismissFinished = { isPriorityOriginHidden = false }
            )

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
                        leadingDotColor = courseDot,
                        inlineStyle = true
                    )
                },
                onOriginVisibilityChanged = { isCourseOriginHidden = it },
                onDismissFinished = { isCourseOriginHidden = false }
            )
        }
    ) {
        val dismissDialog = LocalLiquidDialogDismiss.current

        val performSave = {
            if (canSave) {
                val dueDateStr = selectedDate.toString()
                val dueTimeStr = if (hasDueTime) {
                    String.format(Locale.US, "%02d:%02d", dueHour, dueMinute)
                } else null
                val cleanTitle = title.trim()
                val cleanDesc = description.trim().ifEmpty { null }

                if (taskToEdit != null) {
                    val updatedTask = taskToEdit.copy(priority = selectedPriority)
                    if (onUpdateTaskWithPriority != null) {
                        onUpdateTaskWithPriority(updatedTask, cleanTitle, cleanDesc, selectedCourseId, dueDateStr, dueTimeStr, selectedPriority)
                    } else {
                        onUpdateTask?.invoke(updatedTask, cleanTitle, cleanDesc, selectedCourseId, dueDateStr, dueTimeStr)
                    }
                } else if (onSubmitTaskWithPriority != null) {
                    onSubmitTaskWithPriority(cleanTitle, cleanDesc, selectedCourseId, dueDateStr, dueTimeStr, selectedPriority)
                } else {
                    onAddTask(cleanTitle, cleanDesc, selectedCourseId, dueDateStr, dueTimeStr)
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
                title = if (taskToEdit != null) "Edit Task" else "Add Task",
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
                LiquidFormSection(header = "Task Details") {
                    LiquidFormTextRow(
                        value = title,
                        onValueChange = { title = it },
                        placeholder = "Task Title"
                    )
                    LiquidFormDivider()
                    LiquidFormTextRow(
                        value = description,
                        onValueChange = { description = it },
                        placeholder = "Description (optional)",
                        singleLine = false,
                        minLines = 2,
                        maxLines = 4
                    )
                }

                LiquidFormSection(header = "Priority & Schedule") {
                    LiquidFormPickerRow(
                        title = "Priority",
                        valueText = priorityLabel,
                        leadingDotColor = priorityTint,
                        accentColor = priorityTint,
                        inlineStyle = true,
                        pickerHidden = isPriorityOriginHidden,
                        onPickerBoundsChanged = { priorityAnchorBounds = it },
                        onClick = { showPriorityMenu = true }
                    )

                    LiquidFormDivider()
                    LiquidFormScheduleValueRow(
                        title = "Due Date",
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
                    LiquidFormToggleRow(
                        title = "Include Due Time",
                        checked = hasDueTime,
                        onCheckedChange = { enabled ->
                            hasDueTime = enabled
                            if (!enabled) showTimePicker = false
                        }
                    )

                    if (hasDueTime) {
                        LiquidFormDivider()
                        LiquidFormScheduleValueRow(
                            title = "Due Time",
                            formattedValue = LocalTime.of(dueHour.coerceIn(0, 23), dueMinute.coerceIn(0, 59)).format(timeFormatter),
                            isExpanded = showTimePicker,
                            onClick = {
                                showTimePicker = !showTimePicker
                                showDatePicker = false
                            }
                        ) {
                            WheelTimePickerInline(
                                initialHour = dueHour,
                                initialMinute = dueMinute,
                                onTimeChanged = { h, m ->
                                    dueHour = h.coerceIn(0, 23)
                                    dueMinute = m.coerceIn(0, 59)
                                }
                            )
                        }
                    }
                }

                LiquidFormSection(header = "Course") {
                    LiquidFormPickerRow(
                        title = "Select Course",
                        valueText = courseLabel,
                        leadingDotColor = courseDot,
                        accentColor = courseAccent,
                        inlineStyle = true,
                        stackWhenLong = true,
                        pickerHidden = isCourseOriginHidden,
                        onPickerBoundsChanged = { courseAnchorBounds = it },
                        onClick = { showCourseMenu = true }
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
            }
        }
    }
}
