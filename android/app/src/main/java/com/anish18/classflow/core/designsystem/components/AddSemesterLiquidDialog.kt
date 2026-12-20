package com.anish18.classflow.core.designsystem.components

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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.anish18.classflow.core.data.model.Semester
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * 1:1 iOS AddSemesterDialog / EditSemesterDialog modal form sheet.
 */
@Composable
fun AddSemesterLiquidDialog(
    visible: Boolean,
    onDismissRequest: () -> Unit,
    onCreateSemester: (name: String, startDate: String, endDate: String) -> Unit,
    editingSemester: Semester? = null,
    onSaveSemester: ((name: String, startDate: String, endDate: String, isActive: Boolean) -> Unit)? = null
) {
    var name by rememberSaveable(editingSemester?.id) { mutableStateOf(editingSemester?.name ?: "") }
    var startLocalDate by remember(editingSemester?.id) {
        mutableStateOf(
            editingSemester?.startDate?.let {
                try { LocalDate.parse(it) } catch (_: Exception) { LocalDate.now() }
            } ?: LocalDate.now()
        )
    }
    var endLocalDate by remember(editingSemester?.id) {
        mutableStateOf(
            editingSemester?.endDate?.let {
                try { LocalDate.parse(it) } catch (_: Exception) { LocalDate.now().plusMonths(4) }
            } ?: LocalDate.now().plusMonths(4)
        )
    }
    var isActive by rememberSaveable(editingSemester?.id) {
        mutableStateOf(editingSemester?.isActive ?: true)
    }
    var showStartDatePicker by remember { mutableStateOf(false) }
    var showEndDatePicker by remember { mutableStateOf(false) }

    LaunchedEffect(visible, editingSemester?.id) {
        if (visible) {
            name = editingSemester?.name ?: ""
            startLocalDate = editingSemester?.startDate?.let {
                try { LocalDate.parse(it) } catch (_: Exception) { LocalDate.now() }
            } ?: LocalDate.now()
            endLocalDate = editingSemester?.endDate?.let {
                try { LocalDate.parse(it) } catch (_: Exception) { LocalDate.now().plusMonths(4) }
            } ?: LocalDate.now().plusMonths(4)
            isActive = editingSemester?.isActive ?: true
            showStartDatePicker = false
            showEndDatePicker = false
        }
    }

    val dateFormatter = remember { DateTimeFormatter.ofPattern("EEE, d MMM yyyy", Locale.US) }
    val canSave = name.trim().isNotEmpty()

    LiquidDialog(
        visible = visible,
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

        val performSave = {
            if (canSave) {
                val startStr = startLocalDate.toString()
                val clampedEnd = if (endLocalDate.isBefore(startLocalDate)) startLocalDate else endLocalDate
                val endStr = clampedEnd.toString()
                if (onSaveSemester != null) {
                    onSaveSemester(name.trim(), startStr, endStr, isActive)
                } else {
                    onCreateSemester(name.trim(), startStr, endStr)
                }
                dismissDialog()
            }
        }

        val groupedCardColor = liquidIosGroupedCardColor()

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
        ) {
            LiquidSheetTopBar(
                title = if (editingSemester != null) "Edit Semester" else "Add Semester",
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
                LiquidFormSection(
                    header = "Semester Details",
                    containerColor = groupedCardColor
                ) {
                    LiquidFormTextRow(
                        value = name,
                        onValueChange = { name = it },
                        placeholder = "Name (e.g. Semester 6, Fall 2026)"
                    )
                    LiquidFormDivider()
                    LiquidFormToggleRow(
                        title = "Set as Current Active Semester",
                        checked = isActive,
                        onCheckedChange = { isActive = it }
                    )
                }

                LiquidFormSection(
                    header = "Duration",
                    containerColor = groupedCardColor
                ) {
                    LiquidFormScheduleValueRow(
                        title = "Start Date",
                        formattedValue = startLocalDate.format(dateFormatter),
                        isExpanded = showStartDatePicker,
                        onClick = {
                            showStartDatePicker = !showStartDatePicker
                            showEndDatePicker = false
                        }
                    ) {
                        WheelDatePickerInline(
                            initialDate = startLocalDate,
                            onDateChanged = { d ->
                                startLocalDate = d
                                if (endLocalDate.isBefore(d)) endLocalDate = d
                            }
                        )
                    }

                    LiquidFormDivider()
                    LiquidFormScheduleValueRow(
                        title = "End Date",
                        formattedValue = endLocalDate.format(dateFormatter),
                        isExpanded = showEndDatePicker,
                        onClick = {
                            showEndDatePicker = !showEndDatePicker
                            showStartDatePicker = false
                        }
                    ) {
                        WheelDatePickerInline(
                            initialDate = endLocalDate,
                            onDateChanged = { d ->
                                endLocalDate = if (d.isBefore(startLocalDate)) startLocalDate else d
                            }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
            }
        }
    }
}
