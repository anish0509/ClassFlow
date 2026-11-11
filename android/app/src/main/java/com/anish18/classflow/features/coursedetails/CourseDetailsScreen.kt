package com.anish18.classflow.features.coursedetails

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.hilt.navigation.compose.hiltViewModel
import com.anish18.classflow.core.data.model.AttendanceStatus
import com.anish18.classflow.core.data.model.ClassSession
import com.anish18.classflow.core.data.model.CourseAttachment
import com.anish18.classflow.core.data.model.Exam
import com.anish18.classflow.core.data.model.Task
import com.anish18.classflow.core.data.model.isActiveOnDate
import com.anish18.classflow.core.designsystem.components.GlassTextButton
import com.anish18.classflow.core.designsystem.components.LiquidCard
import com.anish18.classflow.core.designsystem.components.LiquidDeleteConfirmationDialog
import com.anish18.classflow.core.designsystem.components.LiquidHeader
import com.anish18.classflow.core.designsystem.components.LiquidIconButton
import com.anish18.classflow.core.designsystem.components.LocalBackdrop
import com.anish18.classflow.core.designsystem.glass.backdrop.backdrops.layerBackdrop
import com.anish18.classflow.core.designsystem.glass.backdrop.backdrops.rememberCombinedBackdrop
import com.anish18.classflow.core.designsystem.glass.backdrop.backdrops.rememberLayerBackdrop
import com.anish18.classflow.core.designsystem.theme.CardBackground
import com.anish18.classflow.core.designsystem.theme.FrostedGlassBorder
import com.anish18.classflow.core.designsystem.theme.InterFontFamily
import com.anish18.classflow.core.designsystem.theme.NeonGreen
import com.anish18.classflow.core.designsystem.theme.NeonOrange
import com.anish18.classflow.core.designsystem.theme.NeonRed
import com.anish18.classflow.core.designsystem.theme.TextMuted
import com.anish18.classflow.core.designsystem.theme.TextPrimary
import com.anish18.classflow.core.designsystem.theme.TextSecondary
import com.anish18.classflow.core.designsystem.theme.ThemeState
import com.anish18.classflow.core.designsystem.theme.WaterBlue
import com.anish18.classflow.features.classes.AddClassLiquidDialog
import com.anish18.classflow.features.classes.AddCourseLiquidDialog
import com.anish18.classflow.features.tasks.AddExamLiquidDialog
import com.anish18.classflow.features.tasks.AddTaskLiquidDialog
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.haze
import java.io.File
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private fun openAttachmentFile(context: Context, file: File, fileType: String) {
    try {
        val uri = FileProvider.getUriForFile(context, "com.anish18.classflow.fileprovider", file)
        val mimeType = if (fileType.equals("pdf", ignoreCase = true)) "application/pdf" else "image/*"
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mimeType)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    } catch (e: Exception) {
        Toast.makeText(context, "No app available to open this file", Toast.LENGTH_LONG).show()
    }
}

private fun shareAttachmentFile(context: Context, file: File, fileType: String) {
    try {
        val uri = FileProvider.getUriForFile(context, "com.anish18.classflow.fileprovider", file)
        val mimeType = if (fileType.equals("pdf", ignoreCase = true)) "application/pdf" else "*/*"
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share ${file.name}").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        })
    } catch (e: Exception) {
        Toast.makeText(context, "Unable to share attachment", Toast.LENGTH_SHORT).show()
    }
}

@Composable
private fun CourseHeroChip(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit
) {
    val isDark = ThemeState.isDark
    Surface(
        modifier = Modifier
            .clip(CircleShape)
            .clickable(onClick = onClick),
        shape = CircleShape,
        color = tint.copy(alpha = if (isDark) 0.16f else 0.10f),
        border = BorderStroke(0.75.dp, tint.copy(alpha = 0.30f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                color = tint,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = InterFontFamily,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * 1:1 iOS CourseDetailView.swift implementation:
 * 7 structured Glass Cards (Hero, Attendance + Target Goal slider, Weekly Schedule,
 * Assignments & Tasks, Upcoming Exams, Files & Attachments, Delete Course).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CourseDetailsScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CourseDetailsViewModel = hiltViewModel()
) {
    val course by viewModel.course.collectAsState()
    val classes by viewModel.classes.collectAsState()
    val allClasses by viewModel.allClasses.collectAsState()
    val attendance by viewModel.attendance.collectAsState()
    val courseSemester by viewModel.courseSemester.collectAsState()
    val courseExams by viewModel.courseExams.collectAsState()
    val tasks by viewModel.tasks.collectAsState()
    val attachments by viewModel.attachments.collectAsState()
    val holidays by viewModel.holidays.collectAsState()
    val context = LocalContext.current
    val isDark = ThemeState.isDark

    LaunchedEffect(viewModel) {
        viewModel.toastMessage.collect { message ->
            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
        }
    }

    var showEditCourseDialog by remember { mutableStateOf(false) }
    var showClassDialog by remember { mutableStateOf(false) }
    var sessionToEdit by remember { mutableStateOf<ClassSession?>(null) }
    var showTaskDialog by remember { mutableStateOf(false) }
    var taskToEdit by remember { mutableStateOf<Task?>(null) }
    var showExamDialog by remember { mutableStateOf(false) }
    var examToEdit by remember { mutableStateOf<Exam?>(null) }

    var showDeleteCourseConfirmation by remember { mutableStateOf(false) }
    var pendingDeleteSession by remember { mutableStateOf<ClassSession?>(null) }
    var pendingDeleteTask by remember { mutableStateOf<Task?>(null) }
    var pendingDeleteExam by remember { mutableStateOf<Exam?>(null) }
    var pendingDeleteAttachment by remember { mutableStateOf<CourseAttachment?>(null) }

    val attachmentUploadLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            var displayName = "attachment_${System.currentTimeMillis()}"
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (nameIndex != -1 && cursor.moveToFirst()) {
                    displayName = cursor.getString(nameIndex)
                }
            }
            viewModel.addAttachment(displayName, uri, context)
        }
    }

    val activeCourse = course
    val courseColor = remember(activeCourse?.color) {
        try {
            Color(android.graphics.Color.parseColor(activeCourse?.color ?: "#0A84FF"))
        } catch (_: Exception) {
            WaterBlue
        }
    }

    val targetRequirement = activeCourse?.minAttendanceRequirement ?: 75
    val presentCount = remember(attendance) { attendance.count { AttendanceStatus.isAttended(it.status) } }
    val absentCount = remember(attendance) { attendance.count { AttendanceStatus.isAbsent(it.status) } }

    val unmarkedCount = remember(classes, attendance, courseSemester, holidays) {
        val semStart = courseSemester?.let {
            try { LocalDate.parse(it.startDate) } catch (_: Exception) { null }
        }
        val semEnd = courseSemester?.let {
            try { LocalDate.parse(it.endDate) } catch (_: Exception) { null }
        }
        if (semStart == null) {
            0
        } else if (classes.isEmpty()) {
            0
        } else {
            val today = LocalDate.now()
            val nowTime = LocalTime.now()
            val endLimit = if (semEnd != null && semEnd.isBefore(today)) semEnd else today
            val holidayDateSet = holidays.map { it.date }.toSet()
            val scheduledPastSessions = mutableListOf<Pair<String, LocalDate>>()
            var current: LocalDate = semStart
            while (!current.isAfter(endLimit)) {
                val currentStr = current.toString()
                if (!holidayDateSet.contains(currentStr)) {
                    classes.forEach { session ->
                        if (session.isActiveOnDate(current)) {
                            val hasPassed = if (current.isBefore(today)) {
                                true
                            } else if (current.isEqual(today)) {
                                try {
                                    nowTime.isAfter(LocalTime.parse(session.startTime))
                                } catch (_: Exception) {
                                    true
                                }
                            } else false
                            if (hasPassed) {
                                scheduledPastSessions.add(session.id to current)
                            }
                        }
                    }
                }
                current = current.plusDays(1)
            }
            val markedKeys = attendance.map { it.classId to it.date }.toSet()
            scheduledPastSessions.count { (cid, dt) -> !markedKeys.contains(cid to dt.toString()) }
        }
    }

    val totalClasses = presentCount + absentCount + unmarkedCount
    val attendancePct = if (totalClasses > 0) {
        ((presentCount.toFloat() / totalClasses.toFloat()) * 100f).toInt()
    } else 0

    val sortedSessions = remember(classes) {
        val dayOrder = mapOf(
            "monday" to 1, "mon" to 1,
            "tuesday" to 2, "tue" to 2,
            "wednesday" to 3, "wed" to 3,
            "thursday" to 4, "thu" to 4,
            "friday" to 5, "fri" to 5,
            "saturday" to 6, "sat" to 6,
            "sunday" to 7, "sun" to 7
        )
        classes.sortedWith(
            compareBy<ClassSession> { dayOrder[it.dayOfWeek.trim().lowercase()] ?: 8 }
                .thenBy { it.startTime }
        )
    }

    val sortedExams = remember(courseExams) {
        courseExams.sortedWith(compareBy<Exam> { it.isCompleted }.thenBy { it.examDate }.thenBy { it.examTime })
    }

    val localHazeState = remember { HazeState() }
    val statusBarHeight = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val screenBackdrop = LocalBackdrop.current
    val contentBackdrop = rememberLayerBackdrop()
    val combinedBackdrop = rememberCombinedBackdrop(screenBackdrop, contentBackdrop)

    val cardItemBg = if (isDark) Color.White.copy(alpha = 0.055f) else Color.Black.copy(alpha = 0.03f)
    val cardItemBorder = if (isDark) Color.White.copy(alpha = 0.09f) else Color.Black.copy(alpha = 0.07f)

    Box(modifier = modifier.fillMaxSize()) {
        if (activeCourse != null) {
            CompositionLocalProvider(LocalBackdrop provides combinedBackdrop) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .haze(localHazeState)
                    .layerBackdrop(contentBackdrop),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = statusBarHeight + 76.dp,
                    bottom = 120.dp
                ),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // 1. HERO CARD
                item(key = "hero_card") {
                    LiquidCard(
                        modifier = Modifier.fillMaxWidth(),
                        glowColor = courseColor,
                        hazeEnabled = false
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (activeCourse.shortName.isNotBlank()) {
                                    Surface(
                                        shape = CircleShape,
                                        color = courseColor.copy(alpha = 0.16f),
                                        border = BorderStroke(0.75.dp, courseColor.copy(alpha = 0.35f))
                                    ) {
                                        Text(
                                            text = activeCourse.shortName,
                                            color = courseColor,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFamily = InterFontFamily,
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                                Surface(
                                    shape = CircleShape,
                                    color = if (isDark) Color.White.copy(alpha = 0.09f) else Color.Black.copy(alpha = 0.06f)
                                ) {
                                    Text(
                                        text = "${activeCourse.credits} Credits",
                                        color = TextSecondary,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        fontFamily = InterFontFamily,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                    )
                                }
                                if (activeCourse.room.isNotBlank()) {
                                    Surface(
                                        shape = CircleShape,
                                        color = if (isDark) Color.White.copy(alpha = 0.09f) else Color.Black.copy(alpha = 0.06f)
                                    ) {
                                        Text(
                                            text = activeCourse.room,
                                            color = TextSecondary,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            fontFamily = InterFontFamily,
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }

                            Text(
                                text = activeCourse.name,
                                color = TextPrimary,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = InterFontFamily,
                                lineHeight = 27.sp
                            )

                            val hasContactOrMeta = activeCourse.professor.isNotBlank() ||
                                !activeCourse.professorEmail.isNullOrBlank() ||
                                !activeCourse.professorPhone.isNullOrBlank() ||
                                !activeCourse.syllabusUrl.isNullOrBlank() ||
                                (!activeCourse.notes.isNullOrBlank() && !activeCourse.notes.trim().startsWith("[{"))

                            if (hasContactOrMeta) {
                                HorizontalDivider(color = FrostedGlassBorder.copy(alpha = if (isDark) 0.14f else 0.10f))

                                if (activeCourse.professor.isNotBlank()) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Person,
                                            contentDescription = null,
                                            tint = TextSecondary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = activeCourse.professor,
                                            color = TextPrimary,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Medium,
                                            fontFamily = InterFontFamily
                                        )
                                    }
                                }

                                val email = activeCourse.professorEmail?.takeIf { it.isNotBlank() }
                                val phone = activeCourse.professorPhone?.takeIf { it.isNotBlank() }
                                val syllabusUrl = activeCourse.syllabusUrl?.takeIf {
                                    it.isNotBlank() && !it.trim().startsWith("[{")
                                }
                                if (email != null || phone != null || syllabusUrl != null) {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        if (email != null) {
                                            CourseHeroChip(
                                                icon = Icons.Default.Email,
                                                label = "Email",
                                                tint = WaterBlue,
                                                onClick = {
                                                    try {
                                                        context.startActivity(
                                                            Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$email")).apply {
                                                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                            }
                                                        )
                                                    } catch (_: Exception) {
                                                        Toast.makeText(context, "No email app found", Toast.LENGTH_SHORT).show()
                                                    }
                                                }
                                            )
                                        }
                                        if (phone != null) {
                                            CourseHeroChip(
                                                icon = Icons.Default.Call,
                                                label = "Call",
                                                tint = NeonGreen,
                                                onClick = {
                                                    try {
                                                        context.startActivity(
                                                            Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone")).apply {
                                                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                            }
                                                        )
                                                    } catch (_: Exception) {
                                                        Toast.makeText(context, "Unable to open dialer", Toast.LENGTH_SHORT).show()
                                                    }
                                                }
                                            )
                                        }
                                        if (syllabusUrl != null) {
                                            CourseHeroChip(
                                                icon = Icons.AutoMirrored.Filled.OpenInNew,
                                                label = "Syllabus",
                                                tint = courseColor,
                                                onClick = {
                                                    try {
                                                        val normalized = if (syllabusUrl.startsWith("http://") || syllabusUrl.startsWith("https://")) {
                                                            syllabusUrl
                                                        } else "https://$syllabusUrl"
                                                        context.startActivity(
                                                            Intent(Intent.ACTION_VIEW, Uri.parse(normalized)).apply {
                                                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                            }
                                                        )
                                                    } catch (_: Exception) {
                                                        Toast.makeText(context, "Invalid syllabus link", Toast.LENGTH_SHORT).show()
                                                    }
                                                }
                                            )
                                        }
                                    }
                                }

                                val displayNotes = activeCourse.notes?.takeIf {
                                    it.isNotBlank() && !it.trim().startsWith("[{")
                                }
                                if (displayNotes != null) {
                                    Text(
                                        text = displayNotes,
                                        color = TextSecondary,
                                        fontSize = 13.sp,
                                        fontFamily = InterFontFamily,
                                        lineHeight = 18.sp
                                    )
                                }
                            }
                        }
                    }
                }

                // 2. ATTENDANCE STATUS + INLINE TARGET GOAL SLIDER CARD
                item(key = "attendance_card") {
                    CourseAttendanceStatusCard(
                        presentCount = presentCount,
                        absentCount = absentCount,
                        totalClasses = totalClasses,
                        attendancePct = attendancePct,
                        targetGoal = targetRequirement,
                        courseColor = courseColor,
                        onGoalChanged = { newGoal -> viewModel.saveMinAttendanceRequirement(newGoal) }
                    )
                }

                // 3. WEEKLY SCHEDULE CARD
                item(key = "schedule_card") {
                    LiquidCard(modifier = Modifier.fillMaxWidth(), hazeEnabled = false) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Schedule,
                                        contentDescription = null,
                                        tint = courseColor,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = "Weekly Schedule",
                                        color = TextPrimary,
                                        fontSize = 17.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = InterFontFamily
                                    )
                                }
                                GlassTextButton(onClick = {
                                    sessionToEdit = null
                                    showClassDialog = true
                                }) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(Icons.Default.Add, null, tint = WaterBlue, modifier = Modifier.size(15.dp))
                                        Text("Add Session", color = WaterBlue, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }

                            if (sortedSessions.isEmpty()) {
                                Text(
                                    text = "No class sessions added yet.\nTap + Add Session to schedule weekly slots.",
                                    color = TextMuted,
                                    fontSize = 12.5.sp,
                                    fontFamily = InterFontFamily,
                                    lineHeight = 18.sp
                                )
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    sortedSessions.forEach { session ->
                                        val isNonWeekly = session.repeatMode != "weekly" || session.isExtra
                                        val repeatLabel = when {
                                            session.repeatMode.equals("once", ignoreCase = true) || session.isExtra -> "Once"
                                            else -> session.repeatMode.replaceFirstChar { it.uppercase() }
                                        }
                                        val formattedExtraDate = session.extraDate?.let { d ->
                                            try {
                                                LocalDate.parse(d).format(DateTimeFormatter.ofPattern("d MMM", Locale.US))
                                            } catch (_: Exception) {
                                                d
                                            }
                                        }
                                        val roomText = session.room?.takeIf { it.isNotBlank() } ?: activeCourse.room.takeIf { it.isNotBlank() }

                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(cardItemBg, RoundedCornerShape(14.dp))
                                                .border(0.75.dp, cardItemBorder, RoundedCornerShape(14.dp))
                                                .clickable {
                                                    sessionToEdit = session
                                                    showClassDialog = true
                                                }
                                                .padding(horizontal = 12.dp, vertical = 10.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(8.dp)
                                                        .clip(CircleShape)
                                                        .background(courseColor)
                                                )
                                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                    ) {
                                                        Text(
                                                            text = session.dayOfWeek.replaceFirstChar { it.uppercase() },
                                                            color = TextPrimary,
                                                            fontSize = 14.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            fontFamily = InterFontFamily
                                                        )
                                                        if (isNonWeekly) {
                                                            Surface(
                                                                shape = CircleShape,
                                                                color = courseColor.copy(alpha = 0.16f)
                                                            ) {
                                                                Text(
                                                                    text = if (formattedExtraDate != null) "$repeatLabel • $formattedExtraDate" else repeatLabel,
                                                                    color = courseColor,
                                                                    fontSize = 10.sp,
                                                                    fontWeight = FontWeight.Bold,
                                                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                                                )
                                                            }
                                                        }
                                                    }
                                                    Text(
                                                        text = buildString {
                                                            append("${session.startTime} - ${session.endTime}")
                                                            if (!roomText.isNullOrBlank()) append(" • $roomText")
                                                        },
                                                        color = TextSecondary,
                                                        fontSize = 12.sp,
                                                        fontFamily = InterFontFamily
                                                    )
                                                }
                                            }
                                            LiquidIconButton(
                                                icon = Icons.Default.Delete,
                                                contentDescription = "Delete Session",
                                                onClick = { pendingDeleteSession = session },
                                                size = 30.dp,
                                                iconSize = 15.dp,
                                                tint = NeonRed.copy(alpha = 0.85f)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 4. ASSIGNMENTS & TASKS CARD
                item(key = "tasks_card") {
                    LiquidCard(modifier = Modifier.fillMaxWidth(), hazeEnabled = false) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Assignment,
                                        contentDescription = null,
                                        tint = courseColor,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = "Assignments & Tasks",
                                        color = TextPrimary,
                                        fontSize = 17.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = InterFontFamily
                                    )
                                }
                                GlassTextButton(onClick = {
                                    taskToEdit = null
                                    showTaskDialog = true
                                }) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(Icons.Default.Add, null, tint = WaterBlue, modifier = Modifier.size(15.dp))
                                        Text("Add Task", color = WaterBlue, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }

                            if (tasks.isEmpty()) {
                                Text(
                                    text = "No assignments or tasks for this course yet.\nTap + Add Task to create one.",
                                    color = TextMuted,
                                    fontSize = 12.5.sp,
                                    fontFamily = InterFontFamily,
                                    lineHeight = 18.sp
                                )
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    tasks.forEach { task ->
                                        val isDone = task.status.equals("completed", ignoreCase = true)
                                        val priorityColor = when (task.priority.lowercase()) {
                                            "high" -> NeonRed
                                            "medium" -> NeonOrange
                                            else -> TextMuted
                                        }
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(cardItemBg, RoundedCornerShape(14.dp))
                                                .border(0.75.dp, cardItemBorder, RoundedCornerShape(14.dp))
                                                .clickable {
                                                    taskToEdit = task
                                                    showTaskDialog = true
                                                }
                                                .padding(horizontal = 12.dp, vertical = 10.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(22.dp)
                                                        .clip(CircleShape)
                                                        .clickable { viewModel.toggleTaskStatus(task) },
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    if (isDone) {
                                                        Icon(
                                                            imageVector = Icons.Default.CheckCircle,
                                                            contentDescription = "Mark Pending",
                                                            tint = NeonGreen,
                                                            modifier = Modifier.size(18.dp)
                                                        )
                                                    } else {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(16.dp)
                                                                .border(1.5.dp, TextSecondary, CircleShape)
                                                        )
                                                    }
                                                }

                                                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                                    Text(
                                                        text = task.title,
                                                        color = if (isDone) TextMuted else TextPrimary,
                                                        fontSize = 14.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        fontFamily = InterFontFamily,
                                                        textDecoration = if (isDone) TextDecoration.LineThrough else TextDecoration.None,
                                                        maxLines = 2,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                    ) {
                                                        Surface(
                                                            shape = CircleShape,
                                                            color = priorityColor.copy(alpha = 0.14f)
                                                        ) {
                                                            Text(
                                                                text = task.priority.uppercase(),
                                                                color = priorityColor,
                                                                fontSize = 9.5.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.5.dp)
                                                            )
                                                        }
                                                        if (!task.dueDate.isNullOrBlank()) {
                                                            val dueLabel = try {
                                                                LocalDate.parse(task.dueDate).format(DateTimeFormatter.ofPattern("d MMM", Locale.US))
                                                            } catch (_: Exception) {
                                                                task.dueDate
                                                            }
                                                            Text(
                                                                text = if (!task.dueTime.isNullOrBlank()) "$dueLabel • ${task.dueTime}" else dueLabel,
                                                                color = TextSecondary,
                                                                fontSize = 11.5.sp
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                            LiquidIconButton(
                                                icon = Icons.Default.Delete,
                                                contentDescription = "Delete Task",
                                                onClick = { pendingDeleteTask = task },
                                                size = 30.dp,
                                                iconSize = 15.dp,
                                                tint = NeonRed.copy(alpha = 0.85f)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 5. UPCOMING EXAMS CARD
                item(key = "exams_card") {
                    LiquidCard(modifier = Modifier.fillMaxWidth(), hazeEnabled = false) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Event,
                                        contentDescription = null,
                                        tint = courseColor,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = "Upcoming Exams",
                                        color = TextPrimary,
                                        fontSize = 17.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = InterFontFamily
                                    )
                                }
                                GlassTextButton(onClick = {
                                    examToEdit = null
                                    showExamDialog = true
                                }) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(Icons.Default.Add, null, tint = WaterBlue, modifier = Modifier.size(15.dp))
                                        Text("Add Exam", color = WaterBlue, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }

                            if (sortedExams.isEmpty()) {
                                Text(
                                    text = "No exams scheduled for this course.\nTap + Add Exam to add midterms or quizzes.",
                                    color = TextMuted,
                                    fontSize = 12.5.sp,
                                    fontFamily = InterFontFamily,
                                    lineHeight = 18.sp
                                )
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    sortedExams.forEach { exam ->
                                        val formattedDate = try {
                                            LocalDate.parse(exam.examDate).format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.US))
                                        } catch (_: Exception) {
                                            exam.examDate
                                        }
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(cardItemBg, RoundedCornerShape(14.dp))
                                                .border(0.75.dp, cardItemBorder, RoundedCornerShape(14.dp))
                                                .clickable {
                                                    examToEdit = exam
                                                    showExamDialog = true
                                                }
                                                .padding(horizontal = 12.dp, vertical = 10.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(22.dp)
                                                        .clip(CircleShape)
                                                        .clickable { viewModel.toggleExamCompleted(exam) },
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    if (exam.isCompleted) {
                                                        Icon(
                                                            imageVector = Icons.Default.CheckCircle,
                                                            contentDescription = "Mark Pending",
                                                            tint = NeonGreen,
                                                            modifier = Modifier.size(18.dp)
                                                        )
                                                    } else {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(16.dp)
                                                                .border(1.5.dp, NeonOrange, CircleShape)
                                                        )
                                                    }
                                                }
                                                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                    ) {
                                                        Text(
                                                            text = exam.title,
                                                            color = if (exam.isCompleted) TextMuted else TextPrimary,
                                                            fontSize = 14.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            fontFamily = InterFontFamily,
                                                            textDecoration = if (exam.isCompleted) TextDecoration.LineThrough else TextDecoration.None
                                                        )
                                                        Surface(
                                                            shape = CircleShape,
                                                            color = NeonOrange.copy(alpha = 0.16f)
                                                        ) {
                                                            Text(
                                                                text = exam.examType,
                                                                color = NeonOrange,
                                                                fontSize = 10.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                                            )
                                                        }
                                                    }
                                                    Text(
                                                        text = buildString {
                                                            append("$formattedDate • ${exam.examTime}")
                                                            if (!exam.location.isNullOrBlank()) append(" • ${exam.location}")
                                                        },
                                                        color = TextSecondary,
                                                        fontSize = 12.sp
                                                    )
                                                }
                                            }
                                            LiquidIconButton(
                                                icon = Icons.Default.Delete,
                                                contentDescription = "Delete Exam",
                                                onClick = { pendingDeleteExam = exam },
                                                size = 30.dp,
                                                iconSize = 15.dp,
                                                tint = NeonRed.copy(alpha = 0.85f)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 6. FILES & ATTACHMENTS CARD
                item(key = "attachments_card") {
                    CourseAttachmentsCard(
                        attachments = attachments,
                        courseColor = courseColor,
                        onUploadClick = { attachmentUploadLauncher.launch("*/*") },
                        onOpenAttachment = { att ->
                            openAttachmentFile(context, File(att.localPath), att.fileType)
                        },
                        onShareAttachmentClick = { att ->
                            shareAttachmentFile(context, File(att.localPath), att.fileType)
                        },
                        onDeleteAttachmentClick = { att -> pendingDeleteAttachment = att }
                    )
                }

                // 7. DELETE COURSE CARD
                item(key = "delete_card") {
                    CourseDeleteSectionCard(onDeleteCourseClick = { showDeleteCourseConfirmation = true })
                }
            }
            }
        }

        // Top Liquid Header: Glass Back | Centered Short Name | Glass Edit Pill (matches iOS CourseDetailView)
        val editPillColor = if (isDark) Color(0xFF1E1E22).copy(alpha = 0.62f) else Color.White.copy(alpha = 0.78f)
        val editPillBorder = if (isDark) Color.White.copy(alpha = 0.24f) else Color.Black.copy(alpha = 0.08f)
        LiquidHeader(
            title = activeCourse?.shortName?.takeIf { it.isNotBlank() } ?: activeCourse?.name ?: "Course",
            centerTitle = true,
            onBack = onBack,
            hazeState = localHazeState,
            backdrop = combinedBackdrop,
            actions = {
                if (activeCourse != null) {
                    Surface(
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { showEditCourseDialog = true },
                        shape = CircleShape,
                        color = editPillColor,
                        border = BorderStroke(0.8.dp, editPillBorder)
                    ) {
                        Text(
                            text = "Edit",
                            color = TextPrimary,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = InterFontFamily,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                        )
                    }
                }
            }
        )
    }

    if (activeCourse != null) {
        CompositionLocalProvider(LocalBackdrop provides combinedBackdrop) {
            AddCourseLiquidDialog(
                visible = showEditCourseDialog,
                onDismissRequest = { showEditCourseDialog = false },
                onAddCourse = { name, shortName, prof, credits, room, hex ->
                    viewModel.updateCourseDetails(name, shortName, prof, credits, room, hex)
                },
                onSaveCourse = { name, shortName, prof, credits, room, hex, email, phone, syllabusUrl, notes ->
                    viewModel.updateCourseDetails(name, shortName, prof, credits, room, hex, email, phone, syllabusUrl, notes)
                },
                courseToEdit = activeCourse,
                backdrop = combinedBackdrop
            )

            AddClassLiquidDialog(
                visible = showClassDialog,
                courses = listOf(activeCourse),
                onDismissRequest = {
                    showClassDialog = false
                    sessionToEdit = null
                },
                onAddClass = { _, day, start, end, room, repeatMode, extraDate ->
                    viewModel.addClassSession(day, start, end, room, repeatMode, extraDate)
                    showClassDialog = false
                },
                onSaveClassSession = { _, day, start, end, room, repeatMode, extraDate, block, floor ->
                    viewModel.addClassSession(day, start, end, room, repeatMode, extraDate, block, floor)
                    showClassDialog = false
                },
                onUpdateClass = { updatedSession ->
                    viewModel.updateClassSession(updatedSession)
                    showClassDialog = false
                    sessionToEdit = null
                },
                onDeleteClass = { targetSession ->
                    showClassDialog = false
                    sessionToEdit = null
                    pendingDeleteSession = targetSession
                },
                sessionToEdit = sessionToEdit,
                preselectedCourseId = activeCourse.id,
                existingClasses = allClasses,
                backdrop = combinedBackdrop
            )

            AddTaskLiquidDialog(
                visible = showTaskDialog,
                courses = listOf(activeCourse),
                onDismissRequest = {
                    showTaskDialog = false
                    taskToEdit = null
                },
                onAddTask = { title, desc, _, dueDate, dueTime ->
                    viewModel.addTask(title, desc, dueDate, dueTime)
                    showTaskDialog = false
                },
                onSubmitTaskWithPriority = { title, desc, _, dueDate, dueTime, priority ->
                    viewModel.addTask(title, desc, dueDate, dueTime, priority)
                    showTaskDialog = false
                },
                onUpdateTask = { task, title, desc, _, dueDate, dueTime ->
                    viewModel.updateTask(task, title, desc, dueDate, dueTime)
                    showTaskDialog = false
                    taskToEdit = null
                },
                onUpdateTaskWithPriority = { task, title, desc, _, dueDate, dueTime, priority ->
                    viewModel.updateTask(task, title, desc, dueDate, dueTime, priority)
                    showTaskDialog = false
                    taskToEdit = null
                },
                preselectedCourseId = activeCourse.id,
                taskToEdit = taskToEdit,
                backdrop = combinedBackdrop
            )

            AddExamLiquidDialog(
                visible = showExamDialog,
                courses = listOf(activeCourse),
                onDismissRequest = {
                    showExamDialog = false
                    examToEdit = null
                },
                onAddExam = { title, examType, _, examDate, examTime, location, notes ->
                    viewModel.addExam(title, examType, examDate, examTime, location, notes)
                    showExamDialog = false
                },
                onUpdateExam = { updatedExam ->
                    viewModel.updateExam(updatedExam)
                    showExamDialog = false
                    examToEdit = null
                },
                onDeleteExam = { target ->
                    showExamDialog = false
                    examToEdit = null
                    pendingDeleteExam = target
                },
                examToEdit = examToEdit,
                initialCourseId = activeCourse.id,
                backdrop = combinedBackdrop
            )

            if (showDeleteCourseConfirmation) {
                LiquidDeleteConfirmationDialog(
                    title = "Delete Course?",
                    message = "Deleting \"${activeCourse.name}\" removes all its scheduled sessions, attendance records, tasks, exams, and attachments.",
                    onConfirm = {
                        showDeleteCourseConfirmation = false
                        viewModel.deleteCourse()
                        onBack()
                    },
                    onDismiss = { showDeleteCourseConfirmation = false }
                )
            }

            pendingDeleteSession?.let { target ->
                LiquidDeleteConfirmationDialog(
                    title = "Delete Class Session?",
                    message = "Remove ${target.dayOfWeek.replaceFirstChar { it.uppercase() }} (${target.startTime} - ${target.endTime}) from this course?",
                    onConfirm = {
                        viewModel.deleteClassSession(target)
                        pendingDeleteSession = null
                    },
                    onDismiss = { pendingDeleteSession = null }
                )
            }

            pendingDeleteTask?.let { target ->
                LiquidDeleteConfirmationDialog(
                    title = "Delete Task?",
                    message = "Are you sure you want to delete \"${target.title}\"? This action cannot be undone.",
                    onConfirm = {
                        viewModel.deleteTask(target)
                        pendingDeleteTask = null
                    },
                    onDismiss = { pendingDeleteTask = null }
                )
            }

            pendingDeleteExam?.let { target ->
                LiquidDeleteConfirmationDialog(
                    title = "Delete Exam?",
                    message = "Are you sure you want to delete \"${target.title}\"? This action cannot be undone.",
                    onConfirm = {
                        viewModel.deleteExam(target)
                        pendingDeleteExam = null
                    },
                    onDismiss = { pendingDeleteExam = null }
                )
            }

            pendingDeleteAttachment?.let { target ->
                LiquidDeleteConfirmationDialog(
                    title = "Delete Attachment?",
                    message = "Remove \"${target.fileName}\" from this course?",
                    onConfirm = {
                        viewModel.deleteAttachment(target)
                        pendingDeleteAttachment = null
                    },
                    onDismiss = { pendingDeleteAttachment = null }
                )
            }
        }
    }
}
