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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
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
import com.anish18.classflow.core.data.model.Course
import com.anish18.classflow.core.designsystem.components.CourseAttendanceGlassCard
import com.anish18.classflow.core.designsystem.components.LiquidButton
import com.anish18.classflow.core.designsystem.components.LiquidCard
import com.anish18.classflow.core.designsystem.components.LiquidDialog

import com.anish18.classflow.core.designsystem.components.LiquidDialogButton
import com.anish18.classflow.core.designsystem.components.LiquidHeader
import com.anish18.classflow.core.designsystem.components.LiquidIconButton
import com.anish18.classflow.core.designsystem.components.LiquidTransparentIconButton
import com.anish18.classflow.core.designsystem.components.IosIconBadge
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.ExperimentalFoundationApi
import com.anish18.classflow.core.designsystem.components.LocalHazeState
import com.anish18.classflow.core.designsystem.components.LocalScreenHazeState
import com.anish18.classflow.core.designsystem.components.LocalBackdrop
import com.anish18.classflow.core.designsystem.components.LocalLiquidGlassBackdrop
import com.anish18.classflow.core.designsystem.components.toLiquidGlassBackdrop
import com.anish18.classflow.core.designsystem.components.CupertinoTopAppBar
import com.anish18.classflow.core.designsystem.glass.backdrop.backdrops.rememberLayerBackdrop
import com.anish18.classflow.core.designsystem.glass.backdrop.backdrops.rememberCombinedBackdrop
import com.anish18.classflow.core.designsystem.glass.backdrop.backdrops.layerBackdrop
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.platform.LocalDensity
import dev.chrisbanes.haze.haze
import com.anish18.classflow.core.designsystem.components.WheelTimePickerDialog
import com.anish18.classflow.core.designsystem.components.WheelTimePickerInline
import com.anish18.classflow.core.designsystem.theme.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import com.anish18.classflow.core.designsystem.components.AppTextField
import java.util.Locale

// Jetpack Compose Native Realtime Blur (Haze)
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.haze
import dev.chrisbanes.haze.hazeChild

@OptIn(ExperimentalMaterial3Api::class, ExperimentalAnimationApi::class, ExperimentalFoundationApi::class)
@Composable
fun MyClassesScreen(
    onCourseClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ClassesViewModel = hiltViewModel()
) {
    val activeSemester by viewModel.activeSemester.collectAsState()
    val semesters by viewModel.semesters.collectAsState()
    val courses by viewModel.courses.collectAsState()
    val classes by viewModel.classes.collectAsState()
    val attendance by viewModel.attendance.collectAsState()
    val holidays by viewModel.holidays.collectAsState()

    val context = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(viewModel) {
        viewModel.toastMessage.collect { message ->
            android.widget.Toast.makeText(context, message, android.widget.Toast.LENGTH_LONG).show()
        }
    }

    var showAddCourseDialog by remember { mutableStateOf(false) }
    var showAddClassDialog by remember { mutableStateOf(false) }
    val localHazeState = remember { HazeState() }
    val screenBackdrop = LocalBackdrop.current
    val classesContentBackdrop = rememberLayerBackdrop()
    val combinedBackdrop = rememberCombinedBackdrop(screenBackdrop, classesContentBackdrop)

    val listState = rememberLazyListState()
    val density = LocalDensity.current
    val scrollOffset by remember {
        derivedStateOf {
            if (listState.firstVisibleItemIndex == 0) {
                listState.firstVisibleItemScrollOffset.toFloat()
            } else {
                with(density) { 48.dp.toPx() }
            }
        }
    }
    val scrollEdgeProgress by animateFloatAsState(
        targetValue = (scrollOffset / with(density) { 24.dp.toPx() }).coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 1f, stiffness = 600f),
        label = "TopScrollEdge"
    )
    val navTitleVisible by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex == 0 &&
                listState.firstVisibleItemScrollOffset < with(density) { 36.dp.toPx() }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        val statusBarHeight = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        // Main Scrollable Screen Content
        LazyColumn(
            state = listState,
            modifier = modifier
                .fillMaxSize()
                .layerBackdrop(classesContentBackdrop)
                .haze(localHazeState),
            contentPadding = PaddingValues(
                top = statusBarHeight + 10.dp,
                bottom = 130.dp,
                start = 16.dp,
                end = 16.dp
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp)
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
                        fontSize = 32.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = InterFontFamily,
                        color = TextPrimary,
                        letterSpacing = (-0.5).sp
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

                itemsIndexed(courses, key = { _, course -> course.id }) { index, course ->
                    val courseSemester = semesters.find { it.id == course.semesterId } ?: activeSemester
                    val dayOrder = remember {
                        mapOf(
                            "monday" to 1, "mon" to 1,
                            "tuesday" to 2, "tue" to 2,
                            "wednesday" to 3, "wed" to 3,
                            "thursday" to 4, "thu" to 4,
                            "friday" to 5, "fri" to 5,
                            "saturday" to 6, "sat" to 6,
                            "sunday" to 7, "sun" to 7
                        )
                    }
                    val courseClasses = remember(classes, course.id) {
                        classes.filter { it.courseId == course.id }
                            .sortedWith(
                                compareBy(
                                    { dayOrder[it.dayOfWeek.lowercase().trim()] ?: 99 },
                                    { it.startTime }
                                )
                            )
                    }
                    val courseAttendanceLogs = remember(courseClasses, attendance) {
                        val sessionIds = courseClasses.map { it.id }.toSet()
                        attendance.filter { it.classId in sessionIds }
                    }
                    val attendanceStats = remember(courseClasses, courseAttendanceLogs, courseSemester, holidays) {
                        val presents = courseAttendanceLogs.count { com.anish18.classflow.core.data.model.AttendanceStatus.isAttended(it.status) }
                        val absents = courseAttendanceLogs.count { com.anish18.classflow.core.data.model.AttendanceStatus.isAbsent(it.status) }
                        
                        val semStart = courseSemester?.let {
                            try { java.time.LocalDate.parse(it.startDate) } catch (e: Exception) { null }
                        }
                        val semEnd = courseSemester?.let {
                            try { java.time.LocalDate.parse(it.endDate) } catch (e: Exception) { null }
                        }
                        
                        val unmarkedCount = if (semStart == null || courseClasses.isEmpty()) {
                            0
                        } else {
                            val today = java.time.LocalDate.now()
                            val nowTime = java.time.LocalTime.now()
                            val endLimit = if (semEnd != null && semEnd.isBefore(today)) semEnd else today
                            val holidayDateSet = holidays.map { it.date }.toSet()
                            
                            val scheduledPastSessions = mutableListOf<Pair<String, java.time.LocalDate>>()
                            var current: java.time.LocalDate = semStart
                            while (!current.isAfter(endLimit)) {
                                val currentStr = current.toString()
                                val isHoliday = holidayDateSet.contains(currentStr)
                                
                                if (!isHoliday) {
                                    val currentDayOfWeek = when (current.dayOfWeek) {
                                        java.time.DayOfWeek.MONDAY -> "Monday"
                                        java.time.DayOfWeek.TUESDAY -> "Tuesday"
                                        java.time.DayOfWeek.WEDNESDAY -> "Wednesday"
                                        java.time.DayOfWeek.THURSDAY -> "Thursday"
                                        java.time.DayOfWeek.FRIDAY -> "Friday"
                                        java.time.DayOfWeek.SATURDAY -> "Saturday"
                                        java.time.DayOfWeek.SUNDAY -> "Sunday"
                                        else -> ""
                                    }
                                    
                                    courseClasses.forEach { session ->
                                        val d = session.dayOfWeek
                                        val normalized = when {
                                            d.startsWith("MON", ignoreCase = true) -> "Monday"
                                            d.startsWith("TUE", ignoreCase = true) -> "Tuesday"
                                            d.startsWith("WED", ignoreCase = true) -> "Wednesday"
                                            d.startsWith("THU", ignoreCase = true) -> "Thursday"
                                            d.startsWith("FRI", ignoreCase = true) -> "Friday"
                                            d.startsWith("SAT", ignoreCase = true) -> "Saturday"
                                            d.startsWith("SUN", ignoreCase = true) -> "Sunday"
                                            else -> d
                                        }
                                        if (normalized == currentDayOfWeek) {
                                            var hasPassed = false
                                            if (current.isBefore(today)) {
                                                hasPassed = true
                                            } else if (current.isEqual(today)) {
                                                try {
                                                    val classStart = java.time.LocalTime.parse(session.startTime)
                                                    if (nowTime.isAfter(classStart)) {
                                                        hasPassed = true
                                                    }
                                                } catch (e: Exception) {
                                                    hasPassed = true
                                                }
                                            }
                                            if (hasPassed) {
                                                scheduledPastSessions.add(Pair(session.id, current))
                                            }
                                        }
                                    }
                                }
                                current = current.plusDays(1)
                            }
                            
                            val markedSessionKeys = courseAttendanceLogs.map { Pair(it.classId, it.date) }.toSet()
                            scheduledPastSessions.count { (classId, date) -> !markedSessionKeys.contains(Pair(classId, date.toString())) }
                        }
                        
                        val totalEligible = presents + absents + unmarkedCount
                        val pct = if (totalEligible > 0) (presents * 100) / totalEligible else 0
                        Triple(presents, totalEligible, pct)
                    }

                    val (attendedCount, totalHeldCount, attendanceRate) = attendanceStats

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidCascadeItem(index = index, key = courses.size)
                            .animateItem(
                                placementSpec = spring(
                                    stiffness = Spring.StiffnessLow,
                                    dampingRatio = Spring.DampingRatioMediumBouncy
                                )
                            )
                    ) {
                        CourseAttendanceGlassCard(
                            course = course,
                            attended = attendedCount,
                            held = totalHeldCount,
                            percentage = attendanceRate,
                            targetGoal = course.minAttendanceRequirement ?: 75,
                            onClick = { onCourseClick(course.id) }
                        )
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

        // Reusable Add Course LiquidDialog
        val liquidClassesBackdrop = remember(combinedBackdrop) { combinedBackdrop.toLiquidGlassBackdrop() }
        CompositionLocalProvider(
            LocalBackdrop provides combinedBackdrop,
            LocalLiquidGlassBackdrop provides liquidClassesBackdrop
        ) {
            AddCourseLiquidDialog(
                visible = showAddCourseDialog,
                onDismissRequest = { showAddCourseDialog = false },
                onAddCourse = { name, shortName, professor, credits, room, colorHex ->
                    viewModel.addCourse(name, shortName, professor, credits, room, colorHex)
                    showAddCourseDialog = false
                }
            )

            // Reusable Add Class LiquidDialog
            AddClassLiquidDialog(
                visible = showAddClassDialog,
                courses = courses,
                existingClasses = classes,
                onDismissRequest = { showAddClassDialog = false },
                onAddClass = { courseId, dayOfWeek, startTime, endTime, room, repeatMode, extraDate ->
                    viewModel.addClassSession(courseId, dayOfWeek, startTime, endTime, room, repeatMode, extraDate)
                    showAddClassDialog = false
                },
                onSaveClassSession = { courseId, dayOfWeek, startTime, endTime, room, repeatMode, extraDate, block, floor ->
                    viewModel.addClassSession(courseId, dayOfWeek, startTime, endTime, room, repeatMode, extraDate, block, floor)
                    showAddClassDialog = false
                },
                onCreateCourseAndClass = { cName, cCode, prof, colorHex, dayOfWeek, startTime, endTime, room, repeatMode, extraDate, block, floor ->
                    viewModel.addCourseAndClassSession(cName, cCode, prof, colorHex, dayOfWeek, startTime, endTime, room, repeatMode, extraDate, block, floor)
                    showAddClassDialog = false
                }
            )
        }


    } // end root Box
} // end MyClassesScreen
