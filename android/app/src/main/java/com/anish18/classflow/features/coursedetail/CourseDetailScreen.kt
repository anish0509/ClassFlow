package com.anish18.classflow.features.coursedetail

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.core.graphics.toColorInt
import androidx.core.net.toUri
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.anish18.classflow.core.data.model.AttendanceStatus
import com.anish18.classflow.core.data.model.ClassSession
import com.anish18.classflow.core.data.model.CourseAttachment
import com.anish18.classflow.core.data.model.Exam
import com.anish18.classflow.core.data.model.Task
import com.anish18.classflow.core.data.model.isActiveOnDate
import com.anish18.classflow.core.designsystem.components.GlassTopAppBar
import com.anish18.classflow.core.designsystem.components.LiquidDeleteConfirmationDialog
import com.anish18.classflow.core.designsystem.components.LocalBackdrop
import com.anish18.classflow.core.designsystem.components.LocalLiquidGlassBackdrop
import com.anish18.classflow.core.designsystem.components.liquidGlassButtonHighlight
import com.anish18.classflow.core.designsystem.components.liquidGlassButtonInput
import com.anish18.classflow.core.designsystem.components.rememberLiquidGlassButtonMotion
import com.anish18.classflow.core.designsystem.components.toLiquidGlassBackdrop
import com.anish18.classflow.core.designsystem.glass.agsl.LiquidGlass
import com.anish18.classflow.core.designsystem.glass.agsl.LiquidGlassBackdrop
import com.anish18.classflow.core.designsystem.glass.agsl.drawLiquidGlass
import com.anish18.classflow.core.designsystem.glass.agsl.effects.applyFloatingChromeGlass
import com.anish18.classflow.core.designsystem.glass.agsl.effects.floatingChromeDepthShadow
import com.anish18.classflow.core.designsystem.glass.agsl.effects.glassFallbackSpecular
import com.anish18.classflow.core.designsystem.glass.agsl.effects.glassFallbackSurfaceColor
import com.anish18.classflow.core.designsystem.glass.agsl.shapes.LiquidCapsule
import com.anish18.classflow.core.designsystem.glass.engine.backdrops.layerBackdrop
import com.anish18.classflow.core.designsystem.glass.engine.backdrops.rememberCombinedBackdrop
import com.anish18.classflow.core.designsystem.glass.engine.backdrops.rememberLayerBackdrop
import com.anish18.classflow.core.designsystem.layout.LocalClassFlowLayoutSpec
import com.anish18.classflow.core.designsystem.layout.responsiveMaxWidth
import com.anish18.classflow.core.designsystem.theme.DarkBackground
import com.anish18.classflow.core.designsystem.theme.InterFontFamily
import com.anish18.classflow.core.designsystem.theme.NeonGreen
import com.anish18.classflow.core.designsystem.theme.TextPrimary
import com.anish18.classflow.core.designsystem.theme.TextSecondary
import com.anish18.classflow.core.designsystem.theme.ThemeState
import com.anish18.classflow.core.designsystem.theme.WaterBlue
import com.anish18.classflow.features.courses.AddClassLiquidDialog
import com.anish18.classflow.features.courses.AddCourseLiquidDialog
import com.anish18.classflow.features.deadlines.AddExamLiquidDialog
import com.anish18.classflow.features.deadlines.AddTaskLiquidDialog
import java.io.File
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

private fun openAttachmentFile(context: Context, file: File, fileType: String) {
    try {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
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
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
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
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(tint.copy(alpha = 0.15f))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(13.dp)
        )
        Text(
            text = label,
            color = tint,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = InterFontFamily,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun CourseSectionHeader(
    title: String,
    actionLabel: String,
    actionColor: Color,
    onActionClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 500f),
        label = "course_section_action_scale"
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            color = TextPrimary,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = InterFontFamily
        )
        Row(
            modifier = Modifier
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .clip(CircleShape)
                .clickable(
                    interactionSource = interaction,
                    indication = null,
                    onClick = onActionClick
                )
                .padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = Icons.Default.AddCircle,
                contentDescription = null,
                tint = actionColor,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = actionLabel,
                color = actionColor,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = InterFontFamily
            )
        }
    }
}

@Composable
private fun CourseRowDeleteIcon(
    contentDescription: String,
    tint: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(28.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Outlined.Delete,
            contentDescription = contentDescription,
            tint = tint.copy(alpha = 0.80f),
            modifier = Modifier.size(15.dp)
        )
    }
}

private fun isTaskOverdue(dueDate: String?, dueTime: String?, isDone: Boolean): Boolean {
    if (isDone || dueDate.isNullOrBlank()) return false
    return try {
        val parsedDate = LocalDate.parse(dueDate)
        val today = LocalDate.now()
        when {
            parsedDate.isBefore(today) -> true
            parsedDate.isAfter(today) -> false
            !dueTime.isNullOrBlank() -> LocalTime.now().isAfter(LocalTime.parse(dueTime))
            else -> false
        }
    } catch (_: Exception) {
        false
    }
}

/**
 * ClassFlow CourseDetailView implementation:
 * 7 structured Glass Cards (Hero, Attendance + Target Goal slider, Weekly Schedule,
 * Assignments & Tasks, Upcoming Exams, Files & Attachments, Delete Course).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CourseDetailScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    courseIdOverride: String? = null,
    isModalSheet: Boolean = false,
    viewModel: CourseDetailViewModel = hiltViewModel()
) {
    LaunchedEffect(courseIdOverride) {
        if (!courseIdOverride.isNullOrBlank()) {
            viewModel.setCourseId(courseIdOverride)
        }
    }
    val course by viewModel.course.collectAsStateWithLifecycle()
    val classes by viewModel.classes.collectAsStateWithLifecycle()
    val allClasses by viewModel.allClasses.collectAsStateWithLifecycle()
    val attendance by viewModel.attendance.collectAsStateWithLifecycle()
    val courseSemester by viewModel.courseSemester.collectAsStateWithLifecycle()
    val courseExams by viewModel.courseExams.collectAsStateWithLifecycle()
    val syllabusTopics by viewModel.syllabusTopics.collectAsStateWithLifecycle()
    val tasks by viewModel.tasks.collectAsStateWithLifecycle()
    val attachments by viewModel.attachments.collectAsStateWithLifecycle()
    val holidays by viewModel.holidays.collectAsStateWithLifecycle()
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
    var showAddSyllabusDialog by remember { mutableStateOf(false) }

    var showDeleteCourseConfirmation by remember { mutableStateOf(false) }
    var pendingDeleteSession by remember { mutableStateOf<ClassSession?>(null) }
    var pendingDeleteTask by remember { mutableStateOf<Task?>(null) }
    var pendingDeleteExam by remember { mutableStateOf<Exam?>(null) }
    var pendingDeleteAttachment by remember { mutableStateOf<CourseAttachment?>(null) }

    val attachmentUploadLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.addAttachment(uri, context)
        }
    }

    val activeCourse = course
    val courseColor = remember(activeCourse?.color) {
        try {
            Color((activeCourse?.color ?: "#0A84FF").toColorInt())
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
        ((presentCount.toFloat() / totalClasses.toFloat()) * 100f).roundToInt().coerceIn(0, 100)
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

    val listState = rememberLazyListState()
    val scrollEdgeProgress = com.anish18.classflow.core.designsystem.components.rememberScrollEdgeProgress(listState)
    val statusBarHeight = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val screenBackdrop = LocalBackdrop.current
    val contentBackdrop = rememberLayerBackdrop()
    val combinedBackdrop = rememberCombinedBackdrop(screenBackdrop, contentBackdrop)
    val liquidContentBackdrop = remember(screenBackdrop) { screenBackdrop.toLiquidGlassBackdrop() }
    val liquidDetailsBackdrop = remember(combinedBackdrop) { combinedBackdrop.toLiquidGlassBackdrop() }

    val elevatedPillFill = if (isDark) Color.White.copy(alpha = 0.09f) else Color.Black.copy(alpha = 0.06f)
    val iosRed = if (isDark) Color(0xFFFF453A) else Color(0xFFFF3B30)
    val iosOrange = if (isDark) Color(0xFFFF9F0A) else Color(0xFFFF9500)
    val iosPink = if (isDark) Color(0xFFFF375F) else Color(0xFFFF2D55)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(DarkBackground)
    ) {
        if (activeCourse != null) {
            CompositionLocalProvider(
                LocalBackdrop provides screenBackdrop,
                LocalLiquidGlassBackdrop provides liquidContentBackdrop
            ) {
            val layoutSpec = LocalClassFlowLayoutSpec.current
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .layerBackdrop(contentBackdrop)
                    .background(DarkBackground),
                contentAlignment = Alignment.TopCenter
            ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .responsiveMaxWidth(layoutSpec.contentMaxWidth)
                    .fillMaxHeight(),
                contentPadding = PaddingValues(
                    start = layoutSpec.horizontalPadding,
                    end = layoutSpec.horizontalPadding,
                    top = if (isModalSheet) 56.dp else statusBarHeight + 62.dp,
                    bottom = navBarBottom + 30.dp
                ),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                // 1. HERO CARD (CourseDetailView lines 53-150)
                item(key = "hero_card") {
                    CourseGroupedCard(
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (activeCourse.shortName.isNotBlank()) {
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(courseColor.copy(alpha = 0.18f))
                                            .padding(horizontal = 10.dp, vertical = 5.dp)
                                    ) {
                                        Text(
                                            text = activeCourse.shortName,
                                            color = courseColor,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFamily = InterFontFamily
                                        )
                                    }
                                } else {
                                    Spacer(modifier = Modifier.widthIn(min = 1.dp))
                                }

                                Text(
                                    text = "${activeCourse.credits} Credits",
                                    color = TextSecondary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFamily = InterFontFamily
                                )
                            }

                            Text(
                                text = activeCourse.name,
                                color = TextPrimary,
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = InterFontFamily,
                                lineHeight = 29.sp
                            )

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f, fill = false),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Person,
                                        contentDescription = null,
                                        tint = TextSecondary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = activeCourse.professor.ifBlank { "Instructor TBA" },
                                        color = TextSecondary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium,
                                        fontFamily = InterFontFamily,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.LocationOn,
                                        contentDescription = null,
                                        tint = TextSecondary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = activeCourse.room.ifBlank { "Room TBA" },
                                        color = TextSecondary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium,
                                        fontFamily = InterFontFamily,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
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
                                            tint = courseColor,
                                            onClick = {
                                                try {
                                                    context.startActivity(
                                                        Intent(Intent.ACTION_SENDTO, "mailto:$email".toUri()).apply {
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
                                                        Intent(Intent.ACTION_DIAL, "tel:$phone".toUri()).apply {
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
                                            tint = WaterBlue,
                                            onClick = {
                                                try {
                                                    val normalized = if (syllabusUrl.startsWith("http://") || syllabusUrl.startsWith("https://")) {
                                                        syllabusUrl
                                                    } else "https://$syllabusUrl"
                                                    context.startActivity(
                                                        Intent(Intent.ACTION_VIEW, normalized.toUri()).apply {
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

                // 3. WEEKLY SCHEDULE CARD (CourseDetailView lines 317-393)
                item(key = "schedule_card") {
                    CourseGroupedCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            CourseSectionHeader(
                                title = "Weekly Schedule",
                                actionLabel = "Add Session",
                                actionColor = courseColor,
                                onActionClick = {
                                    sessionToEdit = null
                                    showClassDialog = true
                                }
                            )

                            if (sortedSessions.isEmpty()) {
                                Text(
                                    text = "No recurring sessions added yet.",
                                    color = TextSecondary,
                                    fontSize = 13.sp,
                                    fontFamily = InterFontFamily
                                )
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    sortedSessions.forEach { session ->
                                        val isNonWeekly = session.repeatMode != "weekly" || session.isExtra
                                        val repeatLabel = when {
                                            session.repeatMode.equals("once", ignoreCase = true) || session.isExtra -> "Once"
                                            else -> session.repeatMode.replaceFirstChar { it.uppercase() }
                                        }
                                        val roomText = session.room?.takeIf { it.isNotBlank() } ?: activeCourse.room.takeIf { it.isNotBlank() }

                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(elevatedPillFill)
                                                .clickable {
                                                    sessionToEdit = session
                                                    showClassDialog = true
                                                }
                                                .padding(horizontal = 12.dp, vertical = 9.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = session.dayOfWeek.replaceFirstChar { it.uppercase() },
                                                color = courseColor,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Bold,
                                                fontFamily = InterFontFamily,
                                                modifier = Modifier.widthIn(min = 90.dp)
                                            )
                                            Text(
                                                text = "${session.startTime} - ${session.endTime}",
                                                style = TextStyle(
                                                    fontFamily = InterFontFamily,
                                                    fontWeight = FontWeight.Medium,
                                                    fontSize = 13.sp,
                                                    color = TextPrimary,
                                                    fontFeatureSettings = "tnum"
                                                ),
                                                maxLines = 1
                                            )
                                            if (isNonWeekly) {
                                                Text(
                                                    text = repeatLabel,
                                                    color = courseColor,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier
                                                        .clip(CircleShape)
                                                        .background(courseColor.copy(alpha = 0.16f))
                                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                            Spacer(modifier = Modifier.weight(1f))
                                            if (!roomText.isNullOrBlank()) {
                                                Text(
                                                    text = roomText,
                                                    color = TextSecondary,
                                                    fontSize = 12.sp,
                                                    fontFamily = InterFontFamily,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            CourseRowDeleteIcon(
                                                contentDescription = "Delete Session",
                                                tint = iosRed,
                                                onClick = { pendingDeleteSession = session }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 4. ASSIGNMENTS & TASKS CARD (CourseDetailView lines 395-462)
                item(key = "tasks_card") {
                    CourseGroupedCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            CourseSectionHeader(
                                title = "Assignments & Tasks",
                                actionLabel = "Add Task",
                                actionColor = iosOrange,
                                onActionClick = {
                                    taskToEdit = null
                                    showTaskDialog = true
                                }
                            )

                            if (tasks.isEmpty()) {
                                Text(
                                    text = "No tasks linked to this course yet.",
                                    color = TextSecondary,
                                    fontSize = 13.sp,
                                    fontFamily = InterFontFamily
                                )
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    tasks.forEach { task ->
                                        val isDone = task.status.equals("completed", ignoreCase = true)
                                        val overdue = isTaskOverdue(task.dueDate, task.dueTime, isDone)
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(elevatedPillFill)
                                                .clickable {
                                                    taskToEdit = task
                                                    showTaskDialog = true
                                                }
                                                .padding(horizontal = 10.dp, vertical = 9.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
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

                                            Text(
                                                text = task.title,
                                                color = if (isDone) TextSecondary else TextPrimary,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Medium,
                                                fontFamily = InterFontFamily,
                                                textDecoration = if (isDone) TextDecoration.LineThrough else TextDecoration.None,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )

                                            if (!task.dueDate.isNullOrBlank()) {
                                                val dueLabel = try {
                                                    LocalDate.parse(task.dueDate).format(DateTimeFormatter.ofPattern("d MMM", Locale.US))
                                                } catch (_: Exception) {
                                                    task.dueDate
                                                }
                                                Text(
                                                    text = if (!task.dueTime.isNullOrBlank()) "$dueLabel • ${task.dueTime}" else dueLabel,
                                                    color = if (overdue) iosRed else TextSecondary,
                                                    fontSize = 11.sp,
                                                    fontFamily = InterFontFamily
                                                )
                                            }
                                            CourseRowDeleteIcon(
                                                contentDescription = "Delete Task",
                                                tint = iosRed,
                                                onClick = { pendingDeleteTask = task }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 5. UPCOMING EXAMS CARD (CourseDetailView lines 464-522)
                item(key = "exams_card") {
                    CourseGroupedCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            CourseSectionHeader(
                                title = "Upcoming Exams",
                                actionLabel = "Add Exam",
                                actionColor = iosPink,
                                onActionClick = {
                                    examToEdit = null
                                    showExamDialog = true
                                }
                            )

                            if (sortedExams.isEmpty()) {
                                Text(
                                    text = "No exams scheduled for this course.",
                                    color = TextSecondary,
                                    fontSize = 13.sp,
                                    fontFamily = InterFontFamily
                                )
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    sortedExams.forEach { exam ->
                                        val formattedDate = try {
                                            LocalDate.parse(exam.examDate).format(DateTimeFormatter.ofPattern("d MMM", Locale.US))
                                        } catch (_: Exception) {
                                            exam.examDate
                                        }
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(elevatedPillFill)
                                                .clickable {
                                                    examToEdit = exam
                                                    showExamDialog = true
                                                }
                                                .padding(10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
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
                                                            .border(1.5.dp, iosPink, CircleShape)
                                                    )
                                                }
                                            }
                                            Column(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(2.dp)
                                            ) {
                                                Text(
                                                    text = exam.title,
                                                    color = if (exam.isCompleted) TextSecondary else TextPrimary,
                                                    fontSize = 14.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    fontFamily = InterFontFamily,
                                                    textDecoration = if (exam.isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = buildString {
                                                        append("$formattedDate • ${exam.examTime}")
                                                        if (!exam.location.isNullOrBlank()) append(" • ${exam.location}")
                                                    },
                                                    color = TextSecondary,
                                                    fontSize = 12.sp,
                                                    fontFamily = InterFontFamily
                                                )
                                            }
                                            Text(
                                                text = exam.examType,
                                                color = iosPink,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                fontFamily = InterFontFamily
                                            )
                                            CourseRowDeleteIcon(
                                                contentDescription = "Delete Exam",
                                                tint = iosRed,
                                                onClick = { pendingDeleteExam = exam }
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

                // 6B. SYLLABUS CHECKLIST & AI STUDY PLAN CARD
                item(key = "syllabus_card") {
                    CourseSyllabusChecklistCard(
                        topics = syllabusTopics,
                        exams = courseExams,
                        courseColor = courseColor,
                        onAddTopicClick = { showAddSyllabusDialog = true },
                        onToggleTopic = { topic -> viewModel.toggleSyllabusTopic(topic) },
                        onLinkExam = { topic, examId -> viewModel.linkSyllabusTopicToExam(topic, examId) },
                        onDeleteTopic = { topic -> viewModel.deleteSyllabusTopic(topic) },
                        onGenerateStudyPlan = { viewModel.generateStudyPlan() }
                    )
                }

                // 7. DELETE COURSE CARD
                item(key = "delete_card") {
                    CourseDeleteSectionCard(onDeleteCourseClick = { showDeleteCourseConfirmation = true })
                }
            }
            }
            }
        }

        // Top Liquid Header: Glass Close/Back | Centered Short Name | Glass Edit Pill (matches glass CourseDetailView)
        GlassTopAppBar(
            title = activeCourse?.shortName?.takeIf { it.isNotBlank() } ?: activeCourse?.name ?: "Course",
            scrollEdgeProgress = scrollEdgeProgress,
            onBack = if (isModalSheet) null else onBack,
            includeStatusBarPadding = !isModalSheet,
            navigationIcon = if (isModalSheet) {
                {
                    CourseHeaderGlassPill(
                        label = "Close",
                        textColor = TextPrimary,
                        liquidBackdrop = liquidDetailsBackdrop,
                        onClick = onBack,
                        modifier = Modifier.padding(start = 8.dp)
                    )
                }
            } else null,
            backdrop = combinedBackdrop,
            actions = {
                if (activeCourse != null) {
                    CourseHeaderGlassPill(
                        label = "Edit",
                        textColor = TextPrimary,
                        liquidBackdrop = liquidDetailsBackdrop,
                        onClick = { showEditCourseDialog = true },
                        modifier = Modifier.padding(end = 8.dp)
                    )
                }
            }
        )
    }

    if (activeCourse != null) {
        CompositionLocalProvider(
            LocalBackdrop provides combinedBackdrop,
            LocalLiquidGlassBackdrop provides liquidDetailsBackdrop
        ) {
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
                onAddExam = { title, examType, _, examDate, examTime, location, notes, reminderMinutesBefore ->
                    viewModel.addExam(title, examType, examDate, examTime, location, notes, reminderMinutesBefore)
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

            AddSyllabusTopicDialog(
                visible = showAddSyllabusDialog,
                exams = courseExams,
                onDismiss = { showAddSyllabusDialog = false },
                onSave = { unitTitle, topicTitle, linkedExamId, mins ->
                    viewModel.addSyllabusTopic(unitTitle, topicTitle, linkedExamId, mins)
                }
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

@Composable
private fun CourseHeaderGlassPill(
    label: String,
    textColor: Color,
    liquidBackdrop: LiquidGlassBackdrop,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val density = androidx.compose.ui.platform.LocalDensity.current
    val isDark = ThemeState.isDark
    val buttonMotion = rememberLiquidGlassButtonMotion(
        pressLift = 4.dp,
        maxTravel = 12.dp,
        dragResponse = 0.28f,
        stretchAmount = 0.08f,
        glowIntensity = 0.22f,
    )
    Box(
        modifier = modifier
            .height(40.dp)
            .drawLiquidGlass(
                backdrop = liquidBackdrop,
                shape = { LiquidCapsule() },
                specular = if (LiquidGlass.supportsRefraction) null else {
                    { glassFallbackSpecular(!isDark) }
                },
                depthShadow = { floatingChromeDepthShadow(!isDark) },
                layerBlock = {
                    with(buttonMotion) { applyTransform() }
                },
                effects = {
                    applyFloatingChromeGlass(
                        density = density,
                        isLightTheme = !isDark,
                    )
                },
                onDrawSurface = if (LiquidGlass.supportsRefraction) null else {
                    { drawRect(glassFallbackSurfaceColor(!isDark)) }
                }
            )
            .liquidGlassButtonHighlight(buttonMotion) { CircleShape }
            .liquidGlassButtonInput(
                motion = buttonMotion,
                consumesDrag = true,
                contentDescription = label,
                onClick = onClick
            )
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = textColor,
            fontSize = 15.5.sp,
            fontWeight = FontWeight.Medium,
            fontFamily = InterFontFamily
        )
    }
}
