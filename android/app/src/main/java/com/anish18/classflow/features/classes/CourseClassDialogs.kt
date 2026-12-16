package com.anish18.classflow.features.classes

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anish18.classflow.core.data.model.ClassSession
import com.anish18.classflow.core.data.model.Course
import com.anish18.classflow.core.designsystem.components.IosLiquidDropdownMenu
import com.anish18.classflow.core.designsystem.components.LiquidCourseColorSelectorRow
import com.anish18.classflow.core.designsystem.components.LiquidDeleteConfirmationDialog
import com.anish18.classflow.core.designsystem.components.LiquidDialog
import com.anish18.classflow.core.designsystem.components.LiquidFormAlertRow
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
import com.anish18.classflow.core.designsystem.components.toLiquidGlassBackdrop
import com.anish18.classflow.core.designsystem.glass.agsl.components.LiquidGlassMenu
import com.anish18.classflow.core.designsystem.glass.agsl.components.LiquidGlassMenuDivider
import com.anish18.classflow.core.designsystem.glass.agsl.components.LiquidGlassMenuHairline
import com.anish18.classflow.core.designsystem.glass.agsl.components.LiquidGlassMenuItem
import com.anish18.classflow.core.designsystem.glass.agsl.components.liquidMenuItemReveal
import com.anish18.classflow.core.designsystem.glass.backdrop.Backdrop
import com.anish18.classflow.core.designsystem.theme.InterFontFamily
import com.anish18.classflow.core.designsystem.theme.TextPrimary
import com.anish18.classflow.core.designsystem.theme.TextSecondary
import com.anish18.classflow.core.designsystem.theme.WaterBlue
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * 1:1 iOS AddCourseDialog / EditCourseDialog modal form sheet.
 */
@Composable
fun AddCourseLiquidDialog(
    visible: Boolean,
    onDismissRequest: () -> Unit,
    onAddCourse: (name: String, shortName: String, professor: String, credits: Int, room: String, colorHex: String) -> Unit,
    courseToEdit: Course? = null,
    onSaveCourse: ((name: String, shortName: String, professor: String, credits: Int, room: String, colorHex: String, email: String?, phone: String?, syllabusUrl: String?, notes: String?) -> Unit)? = null,
    anchorBounds: Rect? = null,
    backdrop: Backdrop = LocalBackdrop.current
) {
    if (!visible) return

    LiquidDialog(
        visible = true,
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
        var name by remember(visible, courseToEdit) { mutableStateOf(courseToEdit?.name ?: "") }
        var shortName by remember(visible, courseToEdit) { mutableStateOf(courseToEdit?.shortName ?: "") }
        var professor by remember(visible, courseToEdit) { mutableStateOf(courseToEdit?.professor ?: "") }
        var credits by remember(visible, courseToEdit) { mutableStateOf((courseToEdit?.credits ?: 3).toString()) }
        var room by remember(visible, courseToEdit) { mutableStateOf(courseToEdit?.room ?: "") }
        var colorHex by remember(visible, courseToEdit) { mutableStateOf(courseToEdit?.color ?: "#8FD8EC") }
        var email by remember(visible, courseToEdit) { mutableStateOf(courseToEdit?.professorEmail ?: "") }
        var phone by remember(visible, courseToEdit) { mutableStateOf(courseToEdit?.professorPhone ?: "") }
        var syllabusUrl by remember(visible, courseToEdit) {
            mutableStateOf(courseToEdit?.syllabusUrl?.takeUnless { it.trim().startsWith("[{") } ?: "")
        }
        var notes by remember(visible, courseToEdit) {
            mutableStateOf(courseToEdit?.notes?.takeUnless { it.trim().startsWith("[{") } ?: "")
        }

        val canSave = name.trim().isNotEmpty() && shortName.trim().isNotEmpty()

        val performSave = {
            if (canSave) {
                val parsedCredits = credits.trim().toIntOrNull()?.coerceAtLeast(1) ?: 3
                val trimmedEmail = email.trim().ifEmpty { null }
                val trimmedPhone = phone.trim().ifEmpty { null }
                val trimmedSyllabus = syllabusUrl.trim().ifEmpty { null }
                val trimmedNotes = notes.trim().ifEmpty { null }

                if (onSaveCourse != null) {
                    onSaveCourse(
                        name.trim(),
                        shortName.trim(),
                        professor.trim(),
                        parsedCredits,
                        room.trim(),
                        colorHex,
                        trimmedEmail,
                        trimmedPhone,
                        trimmedSyllabus,
                        trimmedNotes
                    )
                } else {
                    onAddCourse(
                        name.trim(),
                        shortName.trim(),
                        professor.trim(),
                        parsedCredits,
                        room.trim(),
                        colorHex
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
                title = if (courseToEdit != null) "Edit Course" else "Add Course",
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
                LiquidFormSection(header = "Course Details") {
                    LiquidFormTextRow(
                        value = name,
                        onValueChange = { name = it },
                        placeholder = "Course Name (e.g. Introduction to AI)"
                    )
                    LiquidFormDivider()
                    LiquidFormTextRow(
                        value = shortName,
                        onValueChange = { shortName = it },
                        placeholder = "Short Code (e.g. CS-305)"
                    )
                    LiquidFormDivider()
                    LiquidFormTextRow(
                        value = professor,
                        onValueChange = { professor = it },
                        placeholder = "Professor (e.g. Dr. Varun Dutt)"
                    )
                }

                LiquidFormSection(header = "Location & Credits") {
                    LiquidFormTextRow(
                        value = room,
                        onValueChange = { room = it },
                        placeholder = "Default Room / Hall (e.g. A13-1A)"
                    )
                    LiquidFormDivider()
                    LiquidFormTextRow(
                        value = credits,
                        onValueChange = { credits = it.filter { ch -> ch.isDigit() } },
                        placeholder = "Credits (e.g. 3)",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                }

                LiquidFormSection(header = "Contact & Syllabus (Optional)") {
                    LiquidFormTextRow(
                        value = email,
                        onValueChange = { email = it },
                        placeholder = "Professor Email",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email)
                    )
                    LiquidFormDivider()
                    LiquidFormTextRow(
                        value = phone,
                        onValueChange = { phone = it },
                        placeholder = "Professor Phone",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone)
                    )
                    LiquidFormDivider()
                    LiquidFormTextRow(
                        value = syllabusUrl,
                        onValueChange = { syllabusUrl = it },
                        placeholder = "Syllabus URL",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri)
                    )
                    LiquidFormDivider()
                    LiquidFormTextRow(
                        value = notes,
                        onValueChange = { notes = it },
                        placeholder = "Notes / Course Overview",
                        singleLine = false,
                        minLines = 2,
                        maxLines = 4
                    )
                }

                LiquidFormSection(header = "Accent Color") {
                    LiquidCourseColorSelectorRow(
                        selectedHex = colorHex,
                        onSelectHex = { colorHex = it },
                        swatchSize = 34.dp
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
            }
        }
    }
}

/**
 * 1:1 iOS AddClassDialog / EditClassDialog modal form sheet.
 */
@Composable
fun AddClassLiquidDialog(
    visible: Boolean,
    courses: List<Course>,
    onDismissRequest: () -> Unit,
    onAddClass: (
        courseId: String,
        dayOfWeek: String,
        startTime: String,
        endTime: String,
        room: String?,
        repeatMode: String,
        extraDate: String?
    ) -> Unit,
    onSaveClassSession: ((
        courseId: String,
        dayOfWeek: String,
        startTime: String,
        endTime: String,
        room: String?,
        repeatMode: String,
        extraDate: String?,
        buildingBlock: String?,
        floor: String?
    ) -> Unit)? = null,
    onCreateCourseAndClass: ((
        courseName: String,
        courseCode: String,
        professor: String,
        colorHex: String,
        dayOfWeek: String,
        startTime: String,
        endTime: String,
        room: String?,
        repeatMode: String,
        extraDate: String?,
        buildingBlock: String?,
        floor: String?
    ) -> Unit)? = null,
    onUpdateClass: ((ClassSession) -> Unit)? = null,
    onDeleteClass: ((ClassSession) -> Unit)? = null,
    sessionToEdit: ClassSession? = null,
    preselectedCourseId: String? = null,
    existingClasses: List<ClassSession> = emptyList(),
    anchorBounds: Rect? = null,
    backdrop: Backdrop = LocalBackdrop.current
) {
    if (!visible) return

    val days = remember { listOf("monday", "tuesday", "wednesday", "thursday", "friday", "saturday", "sunday") }
    val repeatOptions = remember {
        listOf(
            "weekly" to "Weekly",
            "once" to "Once",
            "bi-weekly" to "Bi-Weekly",
            "monthly" to "Monthly"
        )
    }

    val initialCourse = remember(visible, sessionToEdit, preselectedCourseId, courses) {
        val targetId = sessionToEdit?.courseId ?: preselectedCourseId
        targetId?.let { id -> courses.find { it.id == id } } ?: courses.firstOrNull()
    }

    val defaultDay = remember(visible, sessionToEdit) {
        if (sessionToEdit != null) {
            normalizeDayName(sessionToEdit.dayOfWeek)
        } else {
            LocalDate.now().dayOfWeek.name.lowercase(Locale.US)
        }
    }

    val initialSlot = remember(visible, sessionToEdit, defaultDay, existingClasses) {
        if (sessionToEdit != null) {
            val s = parseTimeToMinutesSafe(sessionToEdit.startTime)
            val e = parseTimeToMinutesSafe(sessionToEdit.endTime).coerceAtLeast(s + 15)
            s to e
        } else {
            suggestedOpenSlotMinutes(defaultDay, existingClasses)
        }
    }

    var selectedCourseId by remember(visible, sessionToEdit, initialCourse) {
        mutableStateOf(sessionToEdit?.courseId ?: initialCourse?.id ?: "")
    }
    var isCreatingNewCourse by remember(visible, sessionToEdit, courses) {
        mutableStateOf(sessionToEdit == null && courses.isEmpty())
    }
    var newCourseName by remember(visible, sessionToEdit) { mutableStateOf("") }
    var newCourseCode by remember(visible, sessionToEdit) { mutableStateOf("") }
    var newProfessor by remember(visible, sessionToEdit) { mutableStateOf("") }
    var newColorHex by remember(visible, sessionToEdit) { mutableStateOf("#8FD8EC") }

    var startMinutes by remember(visible, sessionToEdit) { mutableIntStateOf(initialSlot.first) }
    var endMinutes by remember(visible, sessionToEdit) { mutableIntStateOf(initialSlot.second) }
    var lastValidDuration by remember(visible, sessionToEdit) {
        mutableIntStateOf((initialSlot.second - initialSlot.first).coerceAtLeast(15))
    }

    var repeatMode by remember(visible, sessionToEdit) {
        mutableStateOf(sessionToEdit?.repeatMode?.lowercase()?.ifBlank { "weekly" } ?: "weekly")
    }
    var selectedDay by remember(visible, sessionToEdit) { mutableStateOf(defaultDay) }
    var extraDate by remember(visible, sessionToEdit) {
        mutableStateOf(
            sessionToEdit?.extraDate?.let {
                try { LocalDate.parse(it) } catch (_: Exception) { LocalDate.now() }
            } ?: LocalDate.now()
        )
    }

    var room by remember(visible, sessionToEdit, initialCourse) {
        mutableStateOf(sessionToEdit?.room ?: initialCourse?.room ?: "")
    }
    var roomAutoFilled by remember(visible, sessionToEdit, initialCourse) {
        mutableStateOf(
            sessionToEdit?.room?.let { it.isNotBlank() && it == initialCourse?.room }
                ?: !initialCourse?.room.isNullOrBlank()
        )
    }
    var buildingBlock by remember(visible, sessionToEdit) { mutableStateOf(sessionToEdit?.buildingBlock ?: "") }
    var floor by remember(visible, sessionToEdit) { mutableStateOf(sessionToEdit?.floor ?: "") }

    // Inline UI expansion states
    var showCourseDropdown by remember { mutableStateOf(false) }
    var showRepeatMenu by remember { mutableStateOf(false) }
    var showDayMenu by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showStartTimePicker by remember { mutableStateOf(false) }
    var showEndTimePicker by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    var courseAnchorBounds by remember { mutableStateOf<Rect?>(null) }
    var repeatAnchorBounds by remember { mutableStateOf<Rect?>(null) }
    var dayAnchorBounds by remember { mutableStateOf<Rect?>(null) }
    var isCourseOriginHidden by remember { mutableStateOf(false) }
    var isRepeatOriginHidden by remember { mutableStateOf(false) }
    var isDayOriginHidden by remember { mutableStateOf(false) }

    val startTimeFormatted = remember(startMinutes) { format24HourTimeStr(startMinutes) }
    val endTimeFormatted = remember(endMinutes) { format24HourTimeStr(endMinutes) }
    val hasValidTimeRange = endMinutes > startMinutes
    val selectedCourse = remember(selectedCourseId, courses) { courses.find { it.id == selectedCourseId } }
    val repeatIcons = remember {
        mapOf(
            "weekly" to Icons.Default.Repeat,
            "once" to Icons.Default.Event,
            "bi-weekly" to Icons.Default.DateRange,
            "monthly" to Icons.Default.CalendarMonth
        )
    }

    val clashingSession = remember(existingClasses, sessionToEdit, repeatMode, selectedDay, extraDate, startMinutes, endMinutes) {
        if (!hasValidTimeRange) null
        else {
            val chosenDay = if (repeatMode == "weekly") {
                selectedDay
            } else {
                extraDate.dayOfWeek.name.lowercase(Locale.US)
            }
            existingClasses.firstOrNull { other ->
                if (sessionToEdit != null && other.id == sessionToEdit.id) return@firstOrNull false
                val oStart = parseTimeToMinutesSafe(other.startTime)
                val oEnd = parseTimeToMinutesSafe(other.endTime)
                val overlaps = oStart < endMinutes && oEnd > startMinutes
                if (!overlaps) return@firstOrNull false
                if (repeatMode == "weekly") {
                    other.repeatMode.equals("weekly", ignoreCase = true) &&
                        other.dayOfWeek.take(3).equals(chosenDay.take(3), ignoreCase = true)
                } else {
                    other.extraDate == extraDate.toString() ||
                        (other.repeatMode.equals("weekly", ignoreCase = true) &&
                            other.dayOfWeek.take(3).equals(chosenDay.take(3), ignoreCase = true))
                }
            }
        }
    }

    val suggestedRooms = remember(existingClasses, courses, selectedCourse) {
        buildList {
            selectedCourse?.room?.trim()?.takeIf { it.isNotEmpty() }?.let { add(it) }
            existingClasses.mapNotNull { it.room?.trim()?.takeIf { r -> r.isNotEmpty() } }.forEach { add(it) }
            courses.map { it.room.trim() }.filter { it.isNotEmpty() }.forEach { add(it) }
        }.distinct().take(6)
    }

    val usingInlineCourse = (isCreatingNewCourse || courses.isEmpty() || selectedCourseId.isEmpty()) &&
        sessionToEdit == null &&
        onCreateCourseAndClass != null
    val courseDisplayText = when {
        usingInlineCourse -> "New Course..."
        selectedCourse != null -> "${selectedCourse.shortName} • ${selectedCourse.name}"
        else -> "Select Course"
    }
    val courseDotColor = if (!usingInlineCourse && selectedCourse != null) {
        parseCourseColorSafe(selectedCourse.color)
    } else null
    val repeatLabel = repeatOptions.find { it.first == repeatMode }?.second ?: "Weekly"
    val dayLabel = selectedDay.replaceFirstChar { it.uppercase() }
    val canSave = hasValidTimeRange && if (usingInlineCourse) {
        newCourseName.trim().isNotEmpty() && newCourseCode.trim().isNotEmpty()
    } else {
        selectedCourse != null
    }

    LiquidDialog(
        visible = true,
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
            val density = LocalDensity.current
            val screenW = with(density) { LocalConfiguration.current.screenWidthDp.dp.toPx() }
            val screenH = with(density) { LocalConfiguration.current.screenHeightDp.dp.toPx() }
            val fallbackAnchor = Rect(screenW / 2f - 20f, screenH / 3f, screenW / 2f + 20f, screenH / 3f + 40f)
            val overlayBackdrop = LocalLiquidGlassBackdrop.current ?: backdrop.toLiquidGlassBackdrop()
            val menuItemTextStyle = remember {
                TextStyle(fontSize = 15.5.sp, fontFamily = InterFontFamily, fontWeight = FontWeight.Normal)
            }
            val pickerSurfaceTint = liquidFormPickerSurfaceColor(WaterBlue)
            val pickerBorderTint = liquidFormPickerBorderColor(WaterBlue)

            if (courses.isNotEmpty()) {
                val activeCourseAnchor = courseAnchorBounds?.takeIf { it != Rect.Zero } ?: fallbackAnchor
                LiquidGlassMenu(
                    expanded = showCourseDropdown,
                    onDismissRequest = { showCourseDropdown = false },
                    anchorBounds = activeCourseAnchor,
                    backdrop = overlayBackdrop,
                    width = 256.dp,
                    cornerRadius = 30.dp,
                    anchorSurfaceColor = pickerSurfaceTint,
                    anchorBorderColor = pickerBorderTint,
                    anchorContent = {
                        LiquidFormPickerPillContent(
                            valueText = courseDisplayText,
                            accentColor = WaterBlue,
                            leadingDotColor = courseDotColor
                        )
                    },
                    onOriginVisibilityChanged = { hidden ->
                        isCourseOriginHidden = hidden
                    },
                    onCollapseFinished = {
                        isCourseOriginHidden = false
                    }
                ) {
                    var courseIdx = 0
                    if (sessionToEdit == null && onCreateCourseAndClass != null) {
                        LiquidGlassMenuItem(
                            text = "New Course...",
                            selected = usingInlineCourse,
                            selectedColor = WaterBlue,
                            textStyle = menuItemTextStyle,
                            modifier = Modifier.liquidMenuItemReveal(courseIdx++),
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = null,
                                    tint = WaterBlue,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            onClick = {
                                selectedCourseId = ""
                                isCreatingNewCourse = true
                                if (roomAutoFilled) {
                                    room = ""
                                    roomAutoFilled = false
                                }
                                showCourseDropdown = false
                            }
                        )
                        LiquidGlassMenuDivider(modifier = Modifier.liquidMenuItemReveal(courseIdx++))
                    }
                    courses.forEachIndexed { idx, c ->
                        if (idx > 0) {
                            LiquidGlassMenuHairline(modifier = Modifier.liquidMenuItemReveal(courseIdx++))
                        }
                        val isCur = !usingInlineCourse && selectedCourseId == c.id
                        LiquidGlassMenuItem(
                            text = "${c.shortName} • ${c.name}",
                            selected = isCur,
                            selectedColor = WaterBlue,
                            textStyle = menuItemTextStyle,
                            modifier = Modifier.liquidMenuItemReveal(courseIdx++),
                            leadingIcon = {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(parseCourseColorSafe(c.color))
                                )
                            },
                            onClick = {
                                selectedCourseId = c.id
                                isCreatingNewCourse = false
                                if (room.trim().isEmpty() || roomAutoFilled) {
                                    room = c.room
                                    roomAutoFilled = c.room.isNotEmpty()
                                }
                                showCourseDropdown = false
                            }
                        )
                    }
                }
            }

            IosLiquidDropdownMenu(
                visible = showRepeatMenu,
                onDismissRequest = { showRepeatMenu = false },
                items = repeatOptions,
                selectedItem = repeatMode,
                onItemSelected = { opt ->
                    repeatMode = opt
                    if (opt in listOf("once", "monthly", "bi-weekly") &&
                        extraDate.dayOfWeek.name.lowercase(Locale.US) != selectedDay
                    ) {
                        extraDate = nextDateMatchingWeekday(selectedDay, LocalDate.now())
                    }
                    showRepeatMenu = false
                },
                anchorBounds = repeatAnchorBounds,
                backdrop = LocalBackdrop.current,
                liquidBackdrop = overlayBackdrop,
                accentColor = WaterBlue,
                width = 196.dp,
                cornerRadius = 30.dp,
                leadingIcons = repeatIcons,
                anchorSurfaceColor = pickerSurfaceTint,
                anchorBorderColor = pickerBorderTint,
                anchorContent = {
                    LiquidFormPickerPillContent(
                        valueText = repeatLabel,
                        accentColor = WaterBlue
                    )
                },
                onOriginVisibilityChanged = { hidden ->
                    isRepeatOriginHidden = hidden
                },
                onDismissFinished = {
                    isRepeatOriginHidden = false
                }
            )

            IosLiquidDropdownMenu(
                visible = showDayMenu,
                onDismissRequest = { showDayMenu = false },
                items = days.map { it to it.replaceFirstChar { ch -> ch.uppercase() } },
                selectedItem = selectedDay,
                onItemSelected = { d ->
                    selectedDay = d
                    if (repeatMode == "bi-weekly") {
                        extraDate = nextDateMatchingWeekday(d, LocalDate.now())
                    }
                    showDayMenu = false
                },
                anchorBounds = dayAnchorBounds,
                backdrop = LocalBackdrop.current,
                liquidBackdrop = overlayBackdrop,
                accentColor = WaterBlue,
                width = 192.dp,
                cornerRadius = 30.dp,
                anchorSurfaceColor = pickerSurfaceTint,
                anchorBorderColor = pickerBorderTint,
                anchorContent = {
                    LiquidFormPickerPillContent(
                        valueText = dayLabel,
                        accentColor = WaterBlue
                    )
                },
                onOriginVisibilityChanged = { hidden ->
                    isDayOriginHidden = hidden
                },
                onDismissFinished = {
                    isDayOriginHidden = false
                }
            )
        }
    ) {
        val dismissDialog = LocalLiquidDialogDismiss.current
        val haptic = LocalHapticFeedback.current
        val dateFormatter = remember { DateTimeFormatter.ofPattern("EEE, d MMM yyyy", Locale.US) }

        val performSave = {
            if (canSave) {
                val resolvedDay = if (repeatMode == "once" || repeatMode == "monthly") {
                    extraDate.dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, Locale.US)
                } else {
                    selectedDay.replaceFirstChar { it.uppercase() }
                }
                val resolvedExtraDate = if (repeatMode == "weekly") null else extraDate.toString()
                val resolvedRoom = room.trim().ifEmpty { selectedCourse?.room?.trim() }?.ifEmpty { null }
                val resolvedBlock = buildingBlock.trim().ifEmpty { null }
                val resolvedFloor = floor.trim().ifEmpty { null }

                if (sessionToEdit != null && onUpdateClass != null) {
                    onUpdateClass(
                        sessionToEdit.copy(
                            courseId = selectedCourse?.id ?: sessionToEdit.courseId,
                            dayOfWeek = resolvedDay,
                            startTime = startTimeFormatted,
                            endTime = endTimeFormatted,
                            room = resolvedRoom,
                            buildingBlock = resolvedBlock,
                            floor = resolvedFloor,
                            repeatMode = repeatMode,
                            isExtra = (repeatMode == "once"),
                            extraDate = resolvedExtraDate
                        )
                    )
                } else if (usingInlineCourse && onCreateCourseAndClass != null) {
                    onCreateCourseAndClass(
                        newCourseName.trim(),
                        newCourseCode.trim(),
                        newProfessor.trim(),
                        newColorHex,
                        resolvedDay,
                        startTimeFormatted,
                        endTimeFormatted,
                        resolvedRoom,
                        repeatMode,
                        resolvedExtraDate,
                        resolvedBlock,
                        resolvedFloor
                    )
                } else {
                    val targetCourseId = selectedCourse?.id
                    if (targetCourseId != null) {
                        if (onSaveClassSession != null) {
                            onSaveClassSession(
                                targetCourseId,
                                resolvedDay,
                                startTimeFormatted,
                                endTimeFormatted,
                                resolvedRoom,
                                repeatMode,
                                resolvedExtraDate,
                                resolvedBlock,
                                resolvedFloor
                            )
                        } else {
                            onAddClass(
                                targetCourseId,
                                resolvedDay,
                                startTimeFormatted,
                                endTimeFormatted,
                                resolvedRoom,
                                repeatMode,
                                resolvedExtraDate
                            )
                        }
                    }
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
                title = if (sessionToEdit != null) "Edit Class" else "Add Class",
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
                // ── Section 1: Course (Selector or Inline "New Course...") ──
                LiquidFormSection(header = "Course") {
                    if (courses.isNotEmpty()) {
                        LiquidFormPickerRow(
                            title = "Course",
                            valueText = courseDisplayText,
                            leadingDotColor = courseDotColor,
                            accentColor = WaterBlue,
                            pickerHidden = isCourseOriginHidden,
                            onPickerBoundsChanged = { courseAnchorBounds = it },
                            onClick = {
                                showDatePicker = false
                                showStartTimePicker = false
                                showEndTimePicker = false
                                showCourseDropdown = true
                            }
                        )

                        if (!usingInlineCourse && selectedCourse != null) {
                            LiquidFormDivider()
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(parseCourseColorSafe(selectedCourse.color))
                                )
                                Text(
                                    text = if (selectedCourse.professor.isBlank()) {
                                        selectedCourse.name
                                    } else {
                                        "${selectedCourse.name} • ${selectedCourse.professor}"
                                    },
                                    color = TextSecondary,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    if (usingInlineCourse) {
                        if (courses.isNotEmpty()) {
                            LiquidFormDivider()
                        }
                        LiquidFormTextRow(
                            value = newCourseName,
                            onValueChange = { newCourseName = it },
                            placeholder = "Course Name (e.g. Distributed Systems)",
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Words,
                                imeAction = ImeAction.Next
                            )
                        )
                        LiquidFormDivider()
                        LiquidFormTextRow(
                            value = newCourseCode,
                            onValueChange = { newCourseCode = it },
                            placeholder = "Short Code (e.g. CS-401)",
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Characters,
                                imeAction = ImeAction.Next
                            )
                        )
                        LiquidFormDivider()
                        LiquidFormTextRow(
                            value = newProfessor,
                            onValueChange = { newProfessor = it },
                            placeholder = "Professor Name (optional)",
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Words,
                                imeAction = ImeAction.Next
                            )
                        )
                        LiquidFormDivider()
                        LiquidCourseColorSelectorRow(
                            selectedHex = newColorHex,
                            onSelectHex = { newColorHex = it },
                            swatchSize = 28.dp
                        )
                    }
                }

                // ── Section 2: Schedule ──
                val showWeekdayPicker = repeatMode == "weekly" || repeatMode == "bi-weekly"
                val usesSpecificDate = repeatMode != "weekly"

                LiquidFormSection(header = "Schedule") {
                    LiquidFormPickerRow(
                        title = "Repeat",
                        valueText = repeatLabel,
                        accentColor = WaterBlue,
                        pickerHidden = isRepeatOriginHidden,
                        onPickerBoundsChanged = { repeatAnchorBounds = it },
                        onClick = {
                            showDatePicker = false
                            showStartTimePicker = false
                            showEndTimePicker = false
                            showRepeatMenu = true
                        }
                    )

                    if (showWeekdayPicker) {
                        LiquidFormDivider()
                        LiquidFormPickerRow(
                            title = "Day",
                            valueText = dayLabel,
                            accentColor = WaterBlue,
                            pickerHidden = isDayOriginHidden,
                            onPickerBoundsChanged = { dayAnchorBounds = it },
                            onClick = {
                                showDatePicker = false
                                showStartTimePicker = false
                                showEndTimePicker = false
                                showDayMenu = true
                            }
                        )
                    }

                    if (usesSpecificDate) {
                        LiquidFormDivider()
                        LiquidFormScheduleValueRow(
                            title = if (repeatMode == "bi-weekly") "Starting Date" else "Date",
                            formattedValue = extraDate.format(dateFormatter),
                            isExpanded = showDatePicker,
                            onClick = {
                                showDatePicker = !showDatePicker
                                showStartTimePicker = false
                                showEndTimePicker = false
                            }
                        ) {
                            WheelDatePickerInline(
                                initialDate = extraDate,
                                onDateChanged = { d ->
                                    extraDate = d
                                    selectedDay = d.dayOfWeek.name.lowercase(Locale.US)
                                }
                            )
                        }
                    }

                    LiquidFormDivider()
                    LiquidFormScheduleValueRow(
                        title = "Start Time",
                        formattedValue = startTimeFormatted,
                        isExpanded = showStartTimePicker,
                        onClick = {
                            showStartTimePicker = !showStartTimePicker
                            showEndTimePicker = false
                            showDatePicker = false
                        }
                    ) {
                        WheelTimePickerInline(
                            initialHour = startMinutes / 60,
                            initialMinute = startMinutes % 60,
                            onTimeChanged = { h, m ->
                                val nextStart = h * 60 + m
                                startMinutes = nextStart
                                endMinutes = minOf(23 * 60 + 59, nextStart + maxOf(15, lastValidDuration))
                            }
                        )
                    }

                    LiquidFormDivider()
                    LiquidFormScheduleValueRow(
                        title = "End Time",
                        formattedValue = endTimeFormatted,
                        isExpanded = showEndTimePicker,
                        onClick = {
                            showEndTimePicker = !showEndTimePicker
                            showStartTimePicker = false
                            showDatePicker = false
                        }
                    ) {
                        WheelTimePickerInline(
                            initialHour = endMinutes / 60,
                            initialMinute = endMinutes % 60,
                            onTimeChanged = { h, m ->
                                val nextEnd = h * 60 + m
                                endMinutes = nextEnd
                                val diff = nextEnd - startMinutes
                                if (diff > 0) lastValidDuration = diff
                            }
                        )
                    }

                    if (!hasValidTimeRange) {
                        LiquidFormDivider()
                        LiquidFormAlertRow(
                            message = "End time must be later than start time.",
                            isError = true
                        )
                    } else if (clashingSession != null) {
                        val clashCourse = courses.find { it.id == clashingSession.courseId }
                        LiquidFormDivider()
                        LiquidFormAlertRow(
                            message = "Clashes with ${clashCourse?.shortName ?: "existing class"} (${clashingSession.startTime} – ${clashingSession.endTime})",
                            isError = false
                        )
                    }
                }

                // ── Section 3: Location ──
                LiquidFormSection(header = "Location") {
                    LiquidFormTextRow(
                        label = "Room",
                        value = room,
                        onValueChange = {
                            room = it
                            if (selectedCourse != null && it != selectedCourse.room) {
                                roomAutoFilled = false
                            }
                        },
                        placeholder = "e.g. LH-101, A13-1A",
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Characters,
                            imeAction = ImeAction.Next
                        )
                    )

                    if (suggestedRooms.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(start = 16.dp, end = 16.dp, bottom = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            suggestedRooms.forEach { recent ->
                                val isCurrent = room.equals(recent, ignoreCase = true)
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(WaterBlue.copy(alpha = if (isCurrent) 0.28f else 0.14f))
                                        .clickable {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            room = recent
                                            roomAutoFilled = false
                                        }
                                        .padding(horizontal = 10.dp, vertical = 5.dp)
                                ) {
                                    Text(
                                        text = recent,
                                        color = WaterBlue,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        fontFamily = InterFontFamily
                                    )
                                }
                            }
                        }
                    }

                    LiquidFormDivider()
                    LiquidFormTextRow(
                        label = "Block",
                        value = buildingBlock,
                        onValueChange = { buildingBlock = it },
                        placeholder = "Optional (e.g. A13)",
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Characters,
                            imeAction = ImeAction.Next
                        )
                    )
                    LiquidFormDivider()
                    LiquidFormTextRow(
                        label = "Floor",
                        value = floor,
                        onValueChange = { floor = it },
                        placeholder = "Optional (e.g. 1st)",
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Words,
                            imeAction = ImeAction.Done
                        )
                    )
                }

                if (sessionToEdit != null && onDeleteClass != null) {
                    LiquidFormSection {
                        LiquidFormDestructiveRow(
                            text = "Delete Class Session",
                            icon = Icons.Outlined.Delete,
                            onClick = { showDeleteConfirm = true }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
            }
        }
    }

    if (showDeleteConfirm && sessionToEdit != null && onDeleteClass != null) {
        LiquidDeleteConfirmationDialog(
            title = "Delete Class Session?",
            message = "This will remove this ${sessionToEdit.dayOfWeek.replaceFirstChar { it.uppercase() }} (${sessionToEdit.startTime}–${sessionToEdit.endTime}) session.",
            onDismiss = { showDeleteConfirm = false },
            onConfirm = {
                showDeleteConfirm = false
                onDeleteClass(sessionToEdit)
                onDismissRequest()
            }
        )
    }
}

private fun normalizeDayName(day: String): String {
    val clean = day.trim().lowercase(Locale.US)
    return when {
        clean.startsWith("mon") -> "monday"
        clean.startsWith("tue") -> "tuesday"
        clean.startsWith("wed") -> "wednesday"
        clean.startsWith("thu") -> "thursday"
        clean.startsWith("fri") -> "friday"
        clean.startsWith("sat") -> "saturday"
        clean.startsWith("sun") -> "sunday"
        else -> "monday"
    }
}

private fun format24HourTimeStr(totalMinutes: Int): String {
    val clamped = totalMinutes.coerceIn(0, 23 * 60 + 59)
    return String.format(Locale.US, "%02d:%02d", clamped / 60, clamped % 60)
}

private fun suggestedOpenSlotMinutes(dayOfWeek: String, existingClasses: List<ClassSession>): Pair<Int, Int> {
    val normalizedDay = normalizeDayName(dayOfWeek)
    val occupied = existingClasses
        .filter { normalizeDayName(it.dayOfWeek) == normalizedDay }
        .map { parseTimeToMinutesSafe(it.startTime) to parseTimeToMinutesSafe(it.endTime) }
    for (hour in 8..20) {
        val start = hour * 60
        val end = start + 50
        val overlaps = occupied.any { (oStart, oEnd) -> oStart < end && oEnd > start }
        if (!overlaps) return start to end
    }
    return 9 * 60 to 9 * 60 + 50
}

private fun nextDateMatchingWeekday(dayName: String, anchor: LocalDate): LocalDate {
    val targetDow = when (normalizeDayName(dayName)) {
        "sunday" -> DayOfWeek.SUNDAY
        "monday" -> DayOfWeek.MONDAY
        "tuesday" -> DayOfWeek.TUESDAY
        "wednesday" -> DayOfWeek.WEDNESDAY
        "thursday" -> DayOfWeek.THURSDAY
        "friday" -> DayOfWeek.FRIDAY
        "saturday" -> DayOfWeek.SATURDAY
        else -> DayOfWeek.MONDAY
    }
    val delta = ((targetDow.value - anchor.dayOfWeek.value) + 7) % 7
    return anchor.plusDays(delta.toLong())
}

private fun parseTimeToMinutesSafe(timeStr: String): Int {
    return try {
        val parts = timeStr.trim().split(":")
        val h = parts[0].toIntOrNull() ?: 9
        val m = parts.getOrNull(1)?.filter { it.isDigit() }?.toIntOrNull() ?: 0
        h * 60 + m
    } catch (_: Exception) {
        9 * 60
    }
}
