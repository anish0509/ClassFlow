package com.anish18.classflow.features.holiday

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anish18.classflow.core.data.model.Holiday
import com.anish18.classflow.core.designsystem.components.LiquidDeleteConfirmationDialog
import com.anish18.classflow.core.designsystem.components.LiquidDialog
import com.anish18.classflow.core.designsystem.components.LiquidFormAlertRow
import com.anish18.classflow.core.designsystem.components.LiquidFormDivider
import com.anish18.classflow.core.designsystem.components.LiquidFormScheduleValueRow
import com.anish18.classflow.core.designsystem.components.LiquidFormSection
import com.anish18.classflow.core.designsystem.components.LiquidFormTextRow
import com.anish18.classflow.core.designsystem.components.LiquidFormToggleRow
import com.anish18.classflow.core.designsystem.components.liquidIosSheetBackground
import com.anish18.classflow.core.designsystem.components.LiquidSheetTopBar
import com.anish18.classflow.core.designsystem.components.LocalBackdrop
import com.anish18.classflow.core.designsystem.components.LocalLiquidDialogDismiss
import com.anish18.classflow.core.designsystem.components.WheelDatePickerInline
import com.anish18.classflow.core.designsystem.glass.backdrop.Backdrop
import com.anish18.classflow.core.designsystem.theme.InterFontFamily
import com.anish18.classflow.core.designsystem.theme.NeonGreen
import com.anish18.classflow.core.designsystem.theme.NeonRed
import com.anish18.classflow.core.designsystem.theme.TextPrimary
import com.anish18.classflow.core.designsystem.theme.TextSecondary
import com.anish18.classflow.core.designsystem.theme.ThemeState
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * iOS-style tactile animated circular checkbox with organic spring bounce physics.
 */
@Composable
fun IosAnimatedCheckbox(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color? = null,
    size: Dp = 24.dp
) {
    val haptic = LocalHapticFeedback.current
    val isDark = ThemeState.isDark
    val fillAccent = accentColor ?: if (isDark) Color.White else Color.Black
    val checkmarkTint = if (fillAccent == Color.White) Color.Black else Color.White

    val bounceScale = remember { Animatable(1f) }
    LaunchedEffect(checked) {
        bounceScale.animateTo(
            targetValue = 0.82f,
            animationSpec = tween(durationMillis = 70, easing = FastOutSlowInEasing)
        )
        bounceScale.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = 0.52f,
                stiffness = Spring.StiffnessMedium
            )
        )
    }

    val checkmarkScale by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = spring(
            dampingRatio = 0.60f,
            stiffness = Spring.StiffnessMedium
        ),
        label = "checkmark_scale"
    )

    val containerBg by animateColorAsState(
        targetValue = if (checked) fillAccent else if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.06f),
        animationSpec = tween(durationMillis = 150),
        label = "checkbox_bg"
    )

    val borderStrokeColor by animateColorAsState(
        targetValue = if (checked) fillAccent else if (isDark) Color.White.copy(alpha = 0.35f) else Color.Black.copy(alpha = 0.25f),
        animationSpec = tween(durationMillis = 150),
        label = "checkbox_border"
    )

    Box(
        modifier = modifier
            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            .clip(CircleShape)
            .clickable(role = Role.Checkbox) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onCheckedChange(!checked)
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(size)
                .graphicsLayer {
                    scaleX = bounceScale.value
                    scaleY = bounceScale.value
                }
                .clip(CircleShape)
                .background(containerBg)
                .border(width = 1.5.dp, color = borderStrokeColor, shape = CircleShape),
            contentAlignment = Alignment.Center
        ) {
            if (checkmarkScale > 0.01f) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = if (checked) "Checked" else "Unchecked",
                    tint = checkmarkTint,
                    modifier = Modifier
                        .size(size * 0.62f)
                        .graphicsLayer {
                            scaleX = checkmarkScale
                            scaleY = checkmarkScale
                            alpha = checkmarkScale.coerceIn(0f, 1f)
                        }
                )
            }
        }
    }
}

/**
 * 1:1 iOS AddHolidayDialog modal form sheet (with optional scheduled holidays manager list).
 */
@Composable
fun AddHolidayLiquidDialog(
    visible: Boolean,
    holidays: List<Holiday> = emptyList(),
    initialDate: LocalDate = LocalDate.now(),
    initialHoliday: Holiday? = null,
    onDismissRequest: () -> Unit,
    onAddHoliday: (date: String, reason: String, isAcademic: Boolean) -> Unit,
    onUpdateHoliday: ((Holiday) -> Unit)? = null,
    onRemoveHoliday: ((Holiday) -> Unit)? = null,
    anchorBounds: Rect? = null,
    backdrop: Backdrop = LocalBackdrop.current
) {
    var editingHoliday by remember { mutableStateOf(initialHoliday) }
    var selectedDate by remember {
        mutableStateOf(
            initialHoliday?.let {
                try { LocalDate.parse(it.date) } catch (_: Exception) { initialDate }
            } ?: initialDate
        )
    }
    var reasonText by remember { mutableStateOf(initialHoliday?.reason ?: "") }
    var isAcademic by remember { mutableStateOf(initialHoliday?.isAcademic ?: true) }
    var showDatePicker by remember { mutableStateOf(false) }
    var pendingDeleteHoliday by remember { mutableStateOf<Holiday?>(null) }

    LaunchedEffect(visible, initialHoliday, initialDate) {
        if (visible) {
            editingHoliday = initialHoliday
            selectedDate = initialHoliday?.let {
                try { LocalDate.parse(it.date) } catch (_: Exception) { initialDate }
            } ?: initialDate
            reasonText = initialHoliday?.reason ?: ""
            isAcademic = initialHoliday?.isAcademic ?: true
            showDatePicker = false
            pendingDeleteHoliday = null
        }
    }

    val dateFormatter = remember { DateTimeFormatter.ofPattern("EEE, d MMM yyyy", Locale.US) }
    val isEditing = editingHoliday != null
    val trimmedReason = reasonText.trim()
    val dateStr = selectedDate.toString()
    val isDuplicate = remember(holidays, dateStr, trimmedReason, editingHoliday?.id) {
        trimmedReason.isNotEmpty() && holidays.any {
            it.id != editingHoliday?.id &&
                it.date == dateStr &&
                it.reason.equals(trimmedReason, ignoreCase = true)
        }
    }
    val canSave = trimmedReason.isNotEmpty() && !isDuplicate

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
        backdrop = backdrop
    ) {
        val dismissDialog = LocalLiquidDialogDismiss.current

        val performSave = {
            if (canSave) {
                val existing = editingHoliday
                if (existing != null && onUpdateHoliday != null) {
                    onUpdateHoliday(
                        existing.copy(
                            date = dateStr,
                            reason = trimmedReason,
                            isAcademic = isAcademic
                        )
                    )
                    dismissDialog()
                } else {
                    onAddHoliday(dateStr, trimmedReason, isAcademic)
                    dismissDialog()
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
        ) {
            LiquidSheetTopBar(
                title = if (isEditing) "Edit Holiday" else "Add Holiday",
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
                LiquidFormSection(header = "Holiday Details") {
                    LiquidFormTextRow(
                        value = reasonText,
                        onValueChange = { reasonText = it },
                        placeholder = "Occasion (e.g. Diwali Break, Tech Fest)"
                    )
                    LiquidFormDivider()
                    LiquidFormScheduleValueRow(
                        title = "Date",
                        formattedValue = selectedDate.format(dateFormatter),
                        isExpanded = showDatePicker,
                        onClick = { showDatePicker = !showDatePicker }
                    ) {
                        WheelDatePickerInline(
                            initialDate = selectedDate,
                            onDateChanged = { d -> selectedDate = d }
                        )
                    }
                    LiquidFormDivider()
                    LiquidFormToggleRow(
                        title = "Academic Break (No Classes)",
                        checked = isAcademic,
                        onCheckedChange = { isAcademic = it }
                    )
                    if (isDuplicate) {
                        LiquidFormDivider()
                        LiquidFormAlertRow(
                            message = "This holiday already exists on $dateStr.",
                            isError = true
                        )
                    } else if (isAcademic) {
                        LiquidFormDivider()
                        LiquidFormAlertRow(
                            message = "Pauses classes & reminders without deleting existing attendance or shifted records.",
                            isError = false
                        )
                    }
                }

                val sortedHolidays = remember(holidays) { holidays.sortedBy { it.date } }
                if (sortedHolidays.isNotEmpty() && !isEditing && onRemoveHoliday != null) {
                    LiquidFormSection(header = "Scheduled Holidays") {
                        sortedHolidays.forEachIndexed { index, holiday ->
                            if (index > 0) {
                                LiquidFormDivider()
                            }
                            val hDate = try {
                                LocalDate.parse(holiday.date).format(dateFormatter)
                            } catch (_: Exception) {
                                holiday.date
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        editingHoliday = holiday
                                        selectedDate = try { LocalDate.parse(holiday.date) } catch (_: Exception) { initialDate }
                                        reasonText = holiday.reason
                                        isAcademic = holiday.isAcademic
                                        showDatePicker = false
                                    }
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.WbSunny,
                                    contentDescription = null,
                                    tint = if (holiday.isAcademic) NeonGreen else TextSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = holiday.reason,
                                        color = TextPrimary,
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        fontFamily = InterFontFamily,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = if (holiday.isAcademic) "$hDate • Academic Break" else hDate,
                                        color = TextSecondary,
                                        fontSize = 12.sp,
                                        fontFamily = InterFontFamily
                                    )
                                }
                                IconButton(
                                    onClick = { pendingDeleteHoliday = holiday },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Delete,
                                        contentDescription = "Delete Holiday",
                                        tint = NeonRed.copy(alpha = 0.80f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
            }
        }
    }

    val deleteTarget = pendingDeleteHoliday
    if (deleteTarget != null && onRemoveHoliday != null) {
        LiquidDeleteConfirmationDialog(
            title = "Delete Holiday?",
            message = "Remove \"${deleteTarget.reason}\" (${deleteTarget.date}) from holidays?",
            onDismiss = { pendingDeleteHoliday = null },
            onConfirm = {
                pendingDeleteHoliday = null
                onRemoveHoliday(deleteTarget)
            }
        )
    }
}
