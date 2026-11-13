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
import com.anish18.classflow.core.data.model.Task
import com.anish18.classflow.core.designsystem.components.LiquidDialog
import com.anish18.classflow.core.designsystem.components.LiquidFormDivider
import com.anish18.classflow.core.designsystem.components.LiquidFormPickerRow
import com.anish18.classflow.core.designsystem.components.LiquidFormScheduleValueRow
import com.anish18.classflow.core.designsystem.components.LiquidFormSection
import com.anish18.classflow.core.designsystem.components.LiquidFormTextRow
import com.anish18.classflow.core.designsystem.components.LiquidFormToggleRow
import com.anish18.classflow.core.designsystem.components.LiquidSheetTopBar
import com.anish18.classflow.core.designsystem.components.LocalBackdrop
import com.anish18.classflow.core.designsystem.components.LocalLiquidDialogDismiss
import com.anish18.classflow.core.designsystem.components.WheelDatePickerInline
import com.anish18.classflow.core.designsystem.components.WheelTimePickerInline
import com.anish18.classflow.core.designsystem.components.parseCourseColorSafe
import com.anish18.classflow.core.designsystem.glass.backdrop.Backdrop
import com.anish18.classflow.core.designsystem.theme.NeonGreen
import com.anish18.classflow.core.designsystem.theme.NeonOrange
import com.anish18.classflow.core.designsystem.theme.NeonRed
import com.anish18.classflow.core.designsystem.theme.TextSecondary
import com.anish18.classflow.core.designsystem.theme.WaterBlue
import java.time.LocalDate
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
    if (!visible) return

    val resolvedCourseId = initialCourseId ?: preselectedCourseId

    var title by remember(visible, taskToEdit) { mutableStateOf(taskToEdit?.title ?: "") }
    var description by remember(visible, taskToEdit) { mutableStateOf(taskToEdit?.description ?: "") }
    var selectedCourseId by remember(visible, taskToEdit, resolvedCourseId) {
        mutableStateOf(taskToEdit?.courseId ?: resolvedCourseId)
    }
    var selectedPriority by remember(visible, taskToEdit) {
        mutableStateOf((taskToEdit?.priority ?: "medium").lowercase(Locale.US))
    }
    var selectedDate by remember(visible, taskToEdit) {
        mutableStateOf(
            taskToEdit?.dueDate?.let {
                try { LocalDate.parse(it) } catch (_: Exception) { LocalDate.now() }
            } ?: LocalDate.now()
        )
    }
    var hasDueTime by remember(visible, taskToEdit) {
        mutableStateOf(taskToEdit == null || !taskToEdit.dueTime.isNullOrBlank())
    }
    val initialTimeParts = remember(visible, taskToEdit) {
        taskToEdit?.dueTime?.let {
            val parts = it.trim().split(":")
            val h = parts.getOrNull(0)?.toIntOrNull() ?: 18
            val m = parts.getOrNull(1)?.filter { c -> c.isDigit() }?.toIntOrNull() ?: 0
            h to m
        } ?: (18 to 0)
    }
    var dueHour by remember(visible, taskToEdit) { mutableIntStateOf(initialTimeParts.first) }
    var dueMinute by remember(visible, taskToEdit) { mutableIntStateOf(initialTimeParts.second) }

    var showPriorityMenu by remember { mutableStateOf(false) }
    var showCourseMenu by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }

    val priorityOptions = remember { listOf("low" to "Low", "medium" to "Medium", "high" to "High") }
    val dateFormatter = remember { DateTimeFormatter.ofPattern("EEE, d MMM yyyy", Locale.US) }
    val priorityLabel = priorityOptions.find { it.first == selectedPriority }?.second ?: "Medium"
    val priorityTint = when (selectedPriority) {
        "high" -> NeonRed
        "low" -> NeonGreen
        else -> NeonOrange
    }
    val selectedCourse = remember(selectedCourseId, courses) { courses.find { it.id == selectedCourseId } }
    val courseLabel = selectedCourse?.let { "${it.shortName} - ${it.name}" } ?: "None"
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
                .wrapContentHeight()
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
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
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
                        accentColor = priorityTint,
                        dropdownExpanded = showPriorityMenu,
                        onClick = { showPriorityMenu = true },
                        onDismissDropdown = { showPriorityMenu = false }
                    ) {
                        priorityOptions.forEach { (key, label) ->
                            DropdownMenuItem(
                                text = { Text(label) },
                                trailingIcon = {
                                    if (selectedPriority == key) {
                                        Icon(Icons.Default.Check, null, tint = WaterBlue)
                                    }
                                },
                                onClick = {
                                    selectedPriority = key
                                    showPriorityMenu = false
                                }
                            )
                        }
                    }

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
                            formattedValue = String.format(Locale.US, "%02d:%02d", dueHour, dueMinute),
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
                                    dueHour = h
                                    dueMinute = m
                                }
                            )
                        }
                    }
                }

                LiquidFormSection(header = "Course") {
                    LiquidFormPickerRow(
                        title = "Select Course",
                        valueText = courseLabel,
                        leadingDotColor = selectedCourse?.let { parseCourseColorSafe(it.color) },
                        accentColor = if (selectedCourse != null) WaterBlue else TextSecondary,
                        dropdownExpanded = showCourseMenu,
                        onClick = { showCourseMenu = true },
                        onDismissDropdown = { showCourseMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("None") },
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
                        courses.forEach { c ->
                            DropdownMenuItem(
                                text = {
                                    Text("${c.shortName} - ${c.name}", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                },
                                trailingIcon = {
                                    if (selectedCourseId == c.id) Icon(Icons.Default.Check, null, tint = WaterBlue)
                                },
                                onClick = {
                                    selectedCourseId = c.id
                                    showCourseMenu = false
                                }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
            }
        }
    }
}
