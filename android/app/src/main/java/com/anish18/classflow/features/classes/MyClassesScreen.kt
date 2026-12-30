package com.anish18.classflow.features.classes

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anish18.classflow.core.designsystem.components.liquidCascadeItem
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.compose.runtime.saveable.rememberSaveable
import com.anish18.classflow.core.data.model.Attendance
import com.anish18.classflow.core.data.model.AttendanceStatus
import com.anish18.classflow.core.data.model.ClassSession
import com.anish18.classflow.core.data.model.Course
import com.anish18.classflow.core.data.model.Holiday
import com.anish18.classflow.core.data.model.Semester
import com.anish18.classflow.core.data.model.isActiveOnDate
import com.anish18.classflow.core.data.model.parseMarkedAtEpochMillis
import com.anish18.classflow.core.designsystem.components.CourseAttendanceGlassCard
import com.anish18.classflow.core.designsystem.components.IosIconBadge
import com.anish18.classflow.core.designsystem.components.CupertinoTopAppBar
import com.anish18.classflow.core.designsystem.components.rememberInlineLargeTitleState
import com.anish18.classflow.core.designsystem.components.parseMinutesFromTimeString
import com.anish18.classflow.core.designsystem.glass.engine.backdrops.rememberLayerBackdrop
import com.anish18.classflow.core.designsystem.glass.engine.backdrops.rememberCombinedBackdrop
import com.anish18.classflow.core.designsystem.glass.engine.backdrops.layerBackdrop
import com.anish18.classflow.core.designsystem.layout.LocalClassFlowLayoutSpec
import com.anish18.classflow.core.designsystem.layout.responsiveMaxWidth
import androidx.compose.foundation.lazy.rememberLazyListState
import com.anish18.classflow.core.designsystem.theme.*
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import kotlin.math.roundToInt

internal data class CourseAttendanceStats(
    val attended: Int,
    val held: Int,
    val percentage: Int
)

internal fun computeCourseAttendanceStats(
    courseClasses: List<ClassSession>,
    courseAttendanceLogs: List<Attendance>,
    courseSemester: Semester?,
    holidays: List<Holiday>,
    today: LocalDate,
    nowTime: LocalTime
): CourseAttendanceStats {
    val dedupedLogs = buildList {
        val manualLogs = courseAttendanceLogs.filter { it.classId.isNullOrBlank() }
        addAll(manualLogs)
        val byClassAndDate = courseAttendanceLogs
            .mapNotNull { att ->
                val classId = att.classId?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                (classId to att.date.trim()) to att
            }
            .groupBy({ it.first }, { it.second })
        byClassAndDate.values.forEach { records ->
            records.maxByOrNull { parseMarkedAtEpochMillis(it.markedAt) }?.let { add(it) }
        }
    }

    val presents = dedupedLogs.count { AttendanceStatus.isAttended(it.status) }
    val absents = dedupedLogs.count { AttendanceStatus.isAbsent(it.status) }

    val semStart = courseSemester?.let {
        try { LocalDate.parse(it.startDate.trim()) } catch (_: Exception) { null }
    }
    val semEnd = courseSemester?.let {
        try { LocalDate.parse(it.endDate.trim()) } catch (_: Exception) { null }
    }

    val unmarkedCount = if (semStart == null || courseClasses.isEmpty()) {
        0
    } else {
        val endLimit = if (semEnd != null && semEnd.isBefore(today)) semEnd else today
        if (semStart.isAfter(endLimit)) {
            0
        } else {
            val academicHolidayDates = holidays.asSequence()
                .filter { it.isAcademic }
                .map { it.date.trim() }
                .toSet()
            val markedKeys = dedupedLogs
                .mapNotNull { att ->
                    val classId = att.classId?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                    classId to att.date.trim()
                }
                .toSet()
            val nowMinutes = nowTime.hour * 60 + nowTime.minute

            var unmarked = 0
            var current: LocalDate = semStart
            while (!current.isAfter(endLimit)) {
                val currentStr = current.toString()
                if (currentStr !in academicHolidayDates) {
                    courseClasses.forEach { session ->
                        if (session.isActiveOnDate(current)) {
                            val hasPassed = when {
                                current.isBefore(today) -> true
                                current.isEqual(today) -> {
                                    val startMins = parseMinutesFromTimeString(session.startTime)
                                    val h = startMins?.let { it / 60 }
                                    val m = startMins?.let { it % 60 }
                                    if (startMins != null && h in 0..23 && m in 0..59) {
                                        nowMinutes > startMins
                                    } else {
                                        false
                                    }
                                }
                                else -> false
                            }
                            if (hasPassed && (session.id to currentStr) !in markedKeys) {
                                unmarked++
                            }
                        }
                    }
                }
                current = current.plusDays(1)
            }
            unmarked
        }
    }

    val totalEligible = presents + absents + unmarkedCount
    val pct = if (totalEligible > 0) {
        ((presents.toFloat() / totalEligible.toFloat()) * 100f).roundToInt().coerceIn(0, 100)
    } else 0
    return CourseAttendanceStats(attended = presents, held = totalEligible, percentage = pct)
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalAnimationApi::class, ExperimentalFoundationApi::class)
@Composable
fun MyClassesScreen(
    onCourseClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ClassesViewModel = hiltViewModel()
) {
    val activeSemester by viewModel.activeSemester.collectAsStateWithLifecycle()
    val semesters by viewModel.semesters.collectAsStateWithLifecycle()
    val courses by viewModel.courses.collectAsStateWithLifecycle()
    val classes by viewModel.classes.collectAsStateWithLifecycle()
    val attendance by viewModel.attendance.collectAsStateWithLifecycle()
    val holidays by viewModel.holidays.collectAsStateWithLifecycle()

    val context = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(viewModel) {
        viewModel.toastMessage.collect { message ->
            android.widget.Toast.makeText(context, message, android.widget.Toast.LENGTH_LONG).show()
        }
    }

    var currentDateTime by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000L)
            currentDateTime = LocalDateTime.now()
        }
    }
    val today = currentDateTime.toLocalDate()
    val nowTime = currentDateTime.toLocalTime()

    val semestersById = remember(semesters) { semesters.associateBy { it.id } }
    val classesByCourseId = remember(classes) { classes.groupBy { it.courseId } }
    val attendanceByCourseId = remember(attendance) { attendance.groupBy { it.courseId } }

    val screenBackdrop = com.anish18.classflow.core.designsystem.components.LocalBackdrop.current
    val classesContentBackdrop = rememberLayerBackdrop()
    val combinedBackdrop = rememberCombinedBackdrop(screenBackdrop, classesContentBackdrop)

    val listState = rememberLazyListState()
    val headerState = rememberInlineLargeTitleState(listState)
    val scrollEdgeProgress = headerState.scrollEdgeProgress
    val navTitleVisible = headerState.navTitleVisible

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        val layoutSpec = LocalClassFlowLayoutSpec.current
        val statusBarHeight = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val columnCount = layoutSpec.courseGridColumns.coerceAtLeast(1)
        val courseRows = remember(courses, columnCount) { courses.chunked(columnCount) }

        // Main Scrollable Screen Content
        LazyColumn(
            state = listState,
            modifier = modifier
                .responsiveMaxWidth(layoutSpec.wideContentMaxWidth)
                .fillMaxHeight()
                .layerBackdrop(classesContentBackdrop),
            contentPadding = PaddingValues(
                top = statusBarHeight + 10.dp,
                bottom = layoutSpec.bottomScrollPadding,
                start = layoutSpec.horizontalPadding,
                end = layoutSpec.horizontalPadding
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item(key = "my_courses_navigation_title") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 4.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "My Courses",
                        fontSize = layoutSpec.largeTitleFontSize,
                        fontWeight = FontWeight.Bold,
                        fontFamily = InterFontFamily,
                        color = TextPrimary,
                        letterSpacing = (-0.5).sp,
                        modifier = Modifier.graphicsLayer { alpha = headerState.largeTitleAlpha }
                    )
                }
            }

            if (courses.isEmpty() && activeSemester != null) {
                item {
                    Box(
                        modifier = Modifier
                            .fillParentMaxSize()
                            .padding(bottom = 120.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            IosIconBadge(
                                icon = Icons.Default.Book,
                                size = 56.dp,
                                iconSize = 26.dp,
                                shape = CircleShape
                            )
                            Text(
                                "No Courses Yet",
                                color = TextPrimary,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "Tap + to add a course or class session to this semester.",
                                color = TextMuted,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }

            itemsIndexed(
                items = courseRows,
                key = { _, row -> row.joinToString("_") { it.id } }
            ) { rowIndex, rowCourses ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateItem(
                            placementSpec = spring(
                                stiffness = Spring.StiffnessLow,
                                dampingRatio = Spring.DampingRatioMediumBouncy
                            )
                        ),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    rowCourses.forEachIndexed { colIndex, course ->
                        val itemIndex = rowIndex * columnCount + colIndex
                        val courseSemester = course.semesterId?.let { semestersById[it] } ?: activeSemester
                        val courseClasses = remember(classesByCourseId, course.id) {
                            classesByCourseId[course.id].orEmpty()
                        }
                        val courseAttendanceLogs = remember(courseClasses, attendanceByCourseId, course.id) {
                            val sessionIds = courseClasses.map { it.id }.toSet()
                            attendanceByCourseId[course.id].orEmpty().filter {
                                (it.classId != null && it.classId in sessionIds) || it.classId == null
                            }
                        }
                        val attendanceStats = remember(courseClasses, courseAttendanceLogs, courseSemester, holidays, today, nowTime.hour, nowTime.minute) {
                            computeCourseAttendanceStats(
                                courseClasses = courseClasses,
                                courseAttendanceLogs = courseAttendanceLogs,
                                courseSemester = courseSemester,
                                holidays = holidays,
                                today = today,
                                nowTime = nowTime
                            )
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .liquidCascadeItem(index = itemIndex, key = courses.size)
                        ) {
                            CourseAttendanceGlassCard(
                                course = course,
                                attended = attendanceStats.attended,
                                held = attendanceStats.held,
                                percentage = attendanceStats.percentage,
                                targetGoal = course.minAttendanceRequirement ?: 75,
                                onClick = { onCourseClick(course.id) }
                            )
                        }
                    }
                    repeat(columnCount - rowCourses.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }

            CupertinoTopAppBar(
                title = "My Courses",
                scrollEdgeProgress = scrollEdgeProgress,
                navTitleVisible = navTitleVisible,
                backdrop = combinedBackdrop,
                modifier = Modifier.align(Alignment.TopCenter)
            )
    } // end root Box
} // end MyClassesScreen
