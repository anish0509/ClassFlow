package com.anish18.classflow.features.weekview

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import android.view.View
import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.core.content.FileProvider
import androidx.hilt.navigation.compose.hiltViewModel
import com.anish18.classflow.core.data.model.Attendance
import com.anish18.classflow.core.data.model.ClassSession
import com.anish18.classflow.core.data.model.Exam
import com.anish18.classflow.core.data.model.isActiveOnDate
import com.anish18.classflow.core.data.model.Holiday
import com.anish18.classflow.core.data.model.Task
import com.anish18.classflow.features.tasks.ExamDetailsLiquidDialog
import com.anish18.classflow.features.holiday.AddHolidayLiquidDialog
import com.anish18.classflow.core.designsystem.components.*
import com.anish18.classflow.core.designsystem.icons.AppIcons
import com.anish18.classflow.core.designsystem.theme.*
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.haze
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import com.anish18.classflow.core.designsystem.glass.backdrop.backdrops.layerBackdrop
import com.anish18.classflow.core.designsystem.glass.backdrop.backdrops.rememberCombinedBackdrop
import com.anish18.classflow.core.designsystem.glass.backdrop.backdrops.rememberLayerBackdrop
import com.anish18.classflow.core.designsystem.glass.backdrop.drawBackdrop
import com.anish18.classflow.core.designsystem.glass.backdrop.effects.blur
import com.anish18.classflow.core.designsystem.glass.backdrop.effects.lens
import com.anish18.classflow.core.designsystem.glass.backdrop.effects.vibrancy
import com.anish18.classflow.core.designsystem.glass.backdrop.highlight.Highlight
import com.anish18.classflow.core.designsystem.glass.shapes.Capsule

enum class ScheduleViewMode(val title: String, val daysCount: Int, val zoomLevel: Int) {
    DAY_1("1 Day", 1, 1),
    DAY_3("3 Days", 3, 2),
    WEEK("Week", 7, 3),
    MONTH("Month", 0, 4)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun WeekViewScreen(
    modifier: Modifier = Modifier,
    viewModel: WeekViewViewModel = hiltViewModel(),
    onCourseClick: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val view = LocalView.current
    var gridBounds by remember { mutableStateOf<Rect?>(null) }

    val activeSemester by viewModel.activeSemester.collectAsState()
    val courses by viewModel.courses.collectAsState()
    val classes by viewModel.classes.collectAsState()
    val attendance by viewModel.attendance.collectAsState()
    val tasks by viewModel.tasks.collectAsState()
    val exams by viewModel.exams.collectAsState()
    val holidays by viewModel.holidays.collectAsState()
    val showTasksOnTimetable by viewModel.showTasksOnTimetable.collectAsState()

    val coroutineScope = rememberCoroutineScope()
    val baseDate = remember { LocalDate.now() }
    val baseMonday = remember(baseDate) {
        baseDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    }
    val dayPagerState = rememberPagerState(initialPage = 5000) { 10000 }
    val threeDayPagerState = rememberPagerState(initialPage = 5000) { 10000 }
    val weekPagerState = rememberPagerState(initialPage = 5000) { 10000 }
    val monthPagerState = rememberPagerState(initialPage = 5000) { 10000 }
    val baseYearMonth = remember { YearMonth.now() }

    var focusedDate by remember { mutableStateOf(LocalDate.now()) }
    var threeDayBaseDate by remember { mutableStateOf(LocalDate.now()) }
    var currentViewMode by remember { mutableStateOf(ScheduleViewMode.WEEK) }
    var showViewModeMenu by remember { mutableStateOf(false) }
    var isViewMenuEffectActive by remember { mutableStateOf(false) }
    var viewMenuAnchorBounds by remember { mutableStateOf<Rect?>(null) }

    fun getPageForDate(mode: ScheduleViewMode, date: LocalDate, day3Base: LocalDate = threeDayBaseDate): Int {
        return when (mode) {
            ScheduleViewMode.DAY_1 -> 5000 + ChronoUnit.DAYS.between(baseDate, date).toInt()
            ScheduleViewMode.DAY_3 -> 5000 + Math.floorDiv(ChronoUnit.DAYS.between(day3Base, date), 3).toInt()
            ScheduleViewMode.WEEK -> {
                val weekMonday = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                5000 + (ChronoUnit.DAYS.between(baseMonday, weekMonday) / 7).toInt()
            }
            ScheduleViewMode.MONTH -> {
                val targetYearMonth = YearMonth.from(date)
                5000 + ChronoUnit.MONTHS.between(baseYearMonth, targetYearMonth).toInt()
            }
        }
    }

    LaunchedEffect(dayPagerState.currentPage) {
        if (currentViewMode == ScheduleViewMode.DAY_1) {
            val offset = (dayPagerState.currentPage - 5000).toLong()
            focusedDate = baseDate.plusDays(offset)
        }
    }
    LaunchedEffect(threeDayPagerState.currentPage, threeDayBaseDate) {
        if (currentViewMode == ScheduleViewMode.DAY_3) {
            val offset = (threeDayPagerState.currentPage - 5000).toLong()
            focusedDate = threeDayBaseDate.plusDays(offset * 3L)
        }
    }
    LaunchedEffect(weekPagerState.currentPage) {
        if (currentViewMode == ScheduleViewMode.WEEK) {
            val offset = (weekPagerState.currentPage - 5000).toLong()
            focusedDate = baseMonday.plusDays(offset * 7L)
        }
    }
    LaunchedEffect(monthPagerState.currentPage) {
        if (currentViewMode == ScheduleViewMode.MONTH) {
            val offset = (monthPagerState.currentPage - 5000).toLong()
            val targetMonth = baseYearMonth.plusMonths(offset)
            val dayClamped = focusedDate.dayOfMonth.coerceAtMost(targetMonth.lengthOfMonth())
            focusedDate = targetMonth.atDay(dayClamped)
        }
    }

    val screenBackdrop = LocalBackdrop.current
    val weekContentBackdrop = rememberLayerBackdrop()
    val combinedBackdrop = rememberCombinedBackdrop(screenBackdrop, weekContentBackdrop)

    val hourHeight = 50.dp
    val startHour = 0
    val totalHours = 24

    val verticalScrollState = rememberScrollState()
    val localHazeState = remember { HazeState() }
    var selectedClassContext by remember { mutableStateOf<Pair<ClassSession, String>?>(null) }
    var selectedTaskForDetail by remember { mutableStateOf<Task?>(null) }
    var selectedExamForDetail by remember { mutableStateOf<Exam?>(null) }
    var holidayToEdit by remember { mutableStateOf<Holiday?>(null) }
    var showHolidayDialog by remember { mutableStateOf(false) }
    var pendingDeleteClass by remember { mutableStateOf<ClassSession?>(null) }
    var pendingDeleteExam by remember { mutableStateOf<Exam?>(null) }
    var pendingDeleteTask by remember { mutableStateOf<Task?>(null) }
    var pendingDeleteHoliday by remember { mutableStateOf<Holiday?>(null) }
    val density = LocalDensity.current

    val activeVisibleDates = remember(
        currentViewMode,
        dayPagerState.currentPage,
        threeDayPagerState.currentPage,
        threeDayBaseDate,
        weekPagerState.currentPage,
        baseDate,
        baseMonday
    ) {
        when (currentViewMode) {
            ScheduleViewMode.DAY_1 -> listOf(baseDate.plusDays((dayPagerState.currentPage - 5000).toLong()))
            ScheduleViewMode.DAY_3 -> {
                val start = threeDayBaseDate.plusDays((threeDayPagerState.currentPage - 5000).toLong() * 3L)
                (0..2).map { start.plusDays(it.toLong()) }
            }
            ScheduleViewMode.WEEK -> {
                val start = baseMonday.plusDays((weekPagerState.currentPage - 5000).toLong() * 7L)
                (0..6).map { start.plusDays(it.toLong()) }
            }
            ScheduleViewMode.MONTH -> emptyList()
        }
    }

    val hasAnyUntimedTasksOnPage = remember(activeVisibleDates, tasks, showTasksOnTimetable) {
        if (!showTasksOnTimetable || activeVisibleDates.isEmpty()) false
        else activeVisibleDates.any { date ->
            val dateStr = date.toString()
            tasks.any { it.dueDate == dateStr && it.dueTime.isNullOrBlank() }
        }
    }
    val untimedRowHeight by animateDpAsState(
        targetValue = if (hasAnyUntimedTasksOnPage) 32.dp else 0.dp,
        animationSpec = tween(durationMillis = 180),
        label = "untimed_tasks_row_height"
    )

    val earliestHour = remember(classes) {
        if (classes.isEmpty()) 8 else {
            val minMin = classes.minOfOrNull { timeToMinutes(it.startTime) } ?: (8 * 60)
            val minHour = minMin / 60
            maxOf(0, minHour - 1)
        }
    }

    LaunchedEffect(earliestHour) {
        val scrollPx = with(density) { (earliestHour.toFloat() * hourHeight.toPx()).toInt() }
        verticalScrollState.scrollTo(scrollPx)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        val statusBarHeight = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val isDark = ThemeState.isDark

        Column(
            modifier = modifier
                .fillMaxSize()
                .haze(localHazeState)
                .padding(top = statusBarHeight + 64.dp)
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .layerBackdrop(weekContentBackdrop)
            ) {
                val totalWidth = maxWidth
                val timelineWidth = 38.dp
                val contentWidth = totalWidth - timelineWidth

                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .onGloballyPositioned { coordinates ->
                            gridBounds = coordinates.boundsInWindow()
                        }
                ) {
                    // 1. FIXED LEFT TIME TIMELINE (STATIONARY & ANCHORED)
                    // During switching between DAY_1, DAY_3, and WEEK, this stays completely static!
                    AnimatedVisibility(
                        visible = currentViewMode != ScheduleViewMode.MONTH,
                        enter = fadeIn(animationSpec = tween(200)) + expandHorizontally(expandFrom = Alignment.Start, animationSpec = tween(220)),
                        exit = fadeOut(animationSpec = tween(160)) + shrinkHorizontally(shrinkTowards = Alignment.Start, animationSpec = tween(200))
                    ) {
                        Column(
                            modifier = Modifier
                                .width(timelineWidth)
                                .fillMaxHeight()
                        ) {
                            // Top Header Spacer (Matches Day Strip Height + optional untimed TASKS row)
                            Spacer(modifier = Modifier.height(58.dp))
                            if (untimedRowHeight > 0.dp) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(untimedRowHeight)
                                        .padding(end = 5.dp),
                                    contentAlignment = Alignment.CenterEnd
                                ) {
                                    Text(
                                        text = "TASKS",
                                        color = TextSecondary.copy(alpha = 0.80f),
                                        fontSize = 8.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 0.4.sp
                                    )
                                }
                            }

                            // Vertical Scrollable Time Labels
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .verticalScroll(verticalScrollState)
                                    .padding(end = 5.dp),
                                horizontalAlignment = Alignment.End
                            ) {
                                (startHour until startHour + totalHours).forEach { hour ->
                                    Box(
                                        modifier = Modifier.height(hourHeight),
                                        contentAlignment = Alignment.TopEnd
                                    ) {
                                        val displayHour = String.format(Locale.US, "%02d:00", hour)
                                        Text(
                                            text = displayHour,
                                            color = TextSecondary.copy(alpha = 0.85f),
                                            fontSize = 8.5.sp,
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.offset(y = (-6).dp)
                                        )
                                    }
                                }
                                // Bottom padding spacer so numbers scroll cleanly above bottom bar
                                Spacer(modifier = Modifier.height(108.dp))
                            }
                        }
                    }

                    // 2. THE SCHEDULE GRID / CALENDAR (ANIMATED CONTENT SCOPED TO GRID ONLY)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    ) {
                        AnimatedContent(
                            targetState = currentViewMode,
                            transitionSpec = {
                                val isZoomingOut = targetState.zoomLevel > initialState.zoomLevel
                                val springSpec = spring<Float>(dampingRatio = 0.84f, stiffness = 340f)
                                val enterFade = tween<Float>(durationMillis = 220, easing = CubicBezierEasing(0.25f, 0.1f, 0.25f, 1f))
                                val exitFade = tween<Float>(durationMillis = 180, easing = CubicBezierEasing(0.25f, 0.1f, 0.25f, 1f))

                                if (isZoomingOut) {
                                    (scaleIn(initialScale = 1.08f, transformOrigin = TransformOrigin.Center, animationSpec = springSpec) + fadeIn(animationSpec = enterFade))
                                        .togetherWith(scaleOut(targetScale = 0.92f, transformOrigin = TransformOrigin.Center, animationSpec = springSpec) + fadeOut(animationSpec = exitFade))
                                } else {
                                    (scaleIn(initialScale = 0.92f, transformOrigin = TransformOrigin.Center, animationSpec = springSpec) + fadeIn(animationSpec = enterFade))
                                        .togetherWith(scaleOut(targetScale = 1.08f, transformOrigin = TransformOrigin.Center, animationSpec = springSpec) + fadeOut(animationSpec = exitFade))
                                }
                            },
                            label = "grid_view_mode_transition",
                            modifier = Modifier
                                .fillMaxSize()
                                .clipToBounds()
                        ) { viewMode ->
                            if (viewMode == ScheduleViewMode.MONTH) {
                                HorizontalPager(
                                    state = monthPagerState,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(bottom = 88.dp)
                                ) { page ->
                                    val pageOffset = (page - 5000).toLong()
                                    val pageYearMonth = remember(page) { baseYearMonth.plusMonths(pageOffset) }
                                    MonthViewGrid(
                                        yearMonth = pageYearMonth,
                                        courses = courses,
                                        classes = classes,
                                        attendance = attendance,
                                        holidays = holidays,
                                        tasks = tasks,
                                        exams = exams,
                                        activeSemester = activeSemester,
                                        showTasksOnTimetable = showTasksOnTimetable,
                                        onDateClick = { date ->
                                            focusedDate = date
                                            val daysDiff = ChronoUnit.DAYS.between(baseDate, date).toInt()
                                            coroutineScope.launch {
                                                dayPagerState.scrollToPage(5000 + daysDiff)
                                            }
                                            currentViewMode = ScheduleViewMode.DAY_1
                                        },
                                        onClassClick = { session, dateStr ->
                                            selectedClassContext = session to dateStr
                                        },
                                        onTaskClick = { task ->
                                            selectedTaskForDetail = task
                                        },
                                        onExamClick = { exam ->
                                            selectedExamForDetail = exam
                                        }
                                    )
                                }
                            } else {
                                val activePagerState = when (viewMode) {
                                    ScheduleViewMode.DAY_1 -> dayPagerState
                                    ScheduleViewMode.DAY_3 -> threeDayPagerState
                                    else -> weekPagerState
                                }

                                HorizontalPager(
                                    state = activePagerState,
                                    modifier = Modifier.fillMaxSize()
                                ) { page ->
                                val pageOffset = (page - 5000).toLong()
                                val targetWeekDays = remember(page, viewMode, baseMonday, baseDate, threeDayBaseDate) {
                                    when (viewMode) {
                                    ScheduleViewMode.DAY_1 -> {
                                        val date = baseDate.plusDays(pageOffset)
                                        val dayName = date.dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, Locale.US)
                                        listOf(dayName to date)
                                    }
                                    ScheduleViewMode.DAY_3 -> {
                                        val startDate = threeDayBaseDate.plusDays(pageOffset * 3L)
                                        (0..2).map { offset ->
                                            val date = startDate.plusDays(offset.toLong())
                                            val dayName = date.dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, Locale.US)
                                            dayName to date
                                        }
                                    }
                                    else -> {
                                        val startDate = baseMonday.plusDays(pageOffset * 7L)
                                        (0..6).map { offset ->
                                            val date = startDate.plusDays(offset.toLong())
                                            val dayName = date.dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, Locale.US)
                                            dayName to date
                                        }
                                    }
                                }
                            }
                        val numDays = targetWeekDays.size
                        val columnWidth = if (contentWidth > 0.dp) contentWidth / numDays else (totalWidth / numDays)

                        Column(modifier = Modifier.fillMaxSize()) {
                            // Week Calendar Grid Header (Mon - Sun) matching iOS WeekView
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(58.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                targetWeekDays.forEach { (dayName, date) ->
                                    val isTodayDate = date.isEqual(LocalDate.now())
                                    val targetDateStr = date.toString()
                                    val dayHolidays = holidays.filter { it.date == targetDateStr }
                                    val isHolidayDay = dayHolidays.isNotEmpty()

                                    Box(
                                        modifier = Modifier
                                            .width(columnWidth)
                                            .fillMaxHeight()
                                            .padding(horizontal = 2.dp, vertical = 3.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable {
                                                focusedDate = date
                                                val targetDayPage = 5000 + ChronoUnit.DAYS.between(baseDate, date).toInt()
                                                coroutineScope.launch {
                                                    dayPagerState.scrollToPage(targetDayPage)
                                                }
                                                currentViewMode = ScheduleViewMode.DAY_1
                                            }
                                            .padding(vertical = 3.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Text(
                                                text = dayName.take(3).uppercase(),
                                                color = when {
                                                    isHolidayDay -> NeonGreen
                                                    isTodayDate -> WaterBlue
                                                    else -> TextSecondary
                                                },
                                                fontSize = 10.sp,
                                                fontWeight = if (isTodayDate) FontWeight.Bold else FontWeight.SemiBold,
                                                letterSpacing = 0.5.sp
                                            )
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(24.dp)
                                                        .clip(CircleShape)
                                                        .background(
                                                            if (isTodayDate) {
                                                                if (isDark) Color.White else WaterBlue
                                                            } else Color.Transparent
                                                        ),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(
                                                        text = date.dayOfMonth.toString(),
                                                        color = when {
                                                            isTodayDate -> if (isDark) Color.Black else Color.White
                                                            isHolidayDay -> NeonGreen
                                                            else -> TextPrimary
                                                        },
                                                        fontSize = 13.5.sp,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                                if (isHolidayDay) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(4.5.dp)
                                                            .clip(CircleShape)
                                                            .background(NeonGreen)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            if (untimedRowHeight > 0.dp) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(untimedRowHeight)
                                        .padding(bottom = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    targetWeekDays.forEach { (_, date) ->
                                        val dateStr = date.toString()
                                        val untimed = remember(tasks, dateStr, showTasksOnTimetable) {
                                            if (showTasksOnTimetable) {
                                                tasks.filter { it.dueDate == dateStr && it.dueTime.isNullOrBlank() }
                                            } else emptyList()
                                        }
                                        Box(
                                            modifier = Modifier
                                                .width(columnWidth)
                                                .fillMaxHeight()
                                                .padding(horizontal = 2.dp),
                                            contentAlignment = Alignment.CenterStart
                                        ) {
                                            if (untimed.isNotEmpty()) {
                                                val firstTask = untimed.first()
                                                val taskCourse = courses.find { it.id == firstTask.courseId }
                                                val taskCourseColor = try {
                                                    Color(android.graphics.Color.parseColor(taskCourse?.color))
                                                } catch (_: Exception) {
                                                    NeonOrange
                                                }
                                                val isTaskDone = firstTask.status.equals("completed", ignoreCase = true)
                                                val isTaskOverdue = !isTaskDone && firstTask.dueDate?.let {
                                                    try { LocalDate.parse(it).isBefore(LocalDate.now()) } catch (_: Exception) { false }
                                                } == true
                                                val pillColor = when {
                                                    isTaskDone -> NeonGreen
                                                    isTaskOverdue -> NeonRed
                                                    else -> taskCourseColor
                                                }
                                                val compactLabel = if (untimed.size > 1) "${firstTask.title} +${untimed.size - 1}" else firstTask.title
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clip(RoundedCornerShape(6.dp))
                                                        .background(pillColor.copy(alpha = 0.22f))
                                                        .clickable { selectedTaskForDetail = firstTask }
                                                        .padding(horizontal = if (numDays > 3) 4.dp else 6.dp, vertical = 3.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = if (isTaskDone) Icons.Default.CheckCircle else Icons.Default.Flag,
                                                        contentDescription = null,
                                                        tint = pillColor,
                                                        modifier = Modifier.size(if (numDays > 3) 8.dp else 9.5.dp)
                                                    )
                                                    Text(
                                                        text = compactLabel,
                                                        color = TextPrimary,
                                                        fontSize = if (numDays > 3) 8.5.sp else 10.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        textDecoration = if (isTaskDone) TextDecoration.LineThrough else TextDecoration.None,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(0.dp)
                                        .background(FrostedGlassBorder.copy(alpha = if (isDark) 0.10f else 0.08f))
                                )
                            }

                            // Timetable Scrollable Grid Container
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .verticalScroll(verticalScrollState)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(columnWidth * numDays)
                                        .height(hourHeight * totalHours + 108.dp)
                                ) {
                                    // Soft, non-harsh horizontal hourly divider lines
                                    val hLineColor = FrostedGlassBorder.copy(alpha = if (isDark) 0.08f else 0.06f)
                                    (0..totalHours).forEach { i ->
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .offset(y = hourHeight * i)
                                                .height(1.dp)
                                                .background(hLineColor)
                                        )
                                    }

                                    // Soft, subtle vertical day divider lines
                                    val vLineColor = FrostedGlassBorder.copy(alpha = if (isDark) 0.05f else 0.04f)
                                    (0..numDays).forEach { i ->
                                        Box(
                                            modifier = Modifier
                                                .offset(x = columnWidth * i)
                                                .height(hourHeight * totalHours)
                                                .width(1.dp)
                                                .background(vLineColor)
                                        )
                                    }

                                    // Today Column Light Glow
                                    targetWeekDays.forEachIndexed { dayIndex, (_, date) ->
                                        if (date.isEqual(LocalDate.now())) {
                                            Box(
                                                modifier = Modifier
                                                    .offset(x = columnWidth * dayIndex)
                                                    .width(columnWidth)
                                                    .height(hourHeight * totalHours)
                                                    .background(
                                                        if (isDark) Color.White.copy(alpha = 0.025f)
                                                        else Color.Black.copy(alpha = 0.015f)
                                                    )
                                                    .border(
                                                        width = 0.8.dp,
                                                        color = if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.05f)
                                                    )
                                            )
                                        }
                                    }

                                    // Unified iOS WeekDayLayout: Sessions + Exams + Timed Tasks sharing horizontal lanes cleanly
                                    targetWeekDays.forEachIndexed { dayIndex, (_, date) ->
                                        val isWithinSemester = activeSemester?.let { sem ->
                                            val dStr = date.toString()
                                            dStr >= sem.startDate && dStr <= sem.endDate
                                        } ?: true

                                        val dateStr = date.toString()
                                        val dayClasses = if (isWithinSemester) {
                                            val activeClasses = classes.filter { it.isActiveOnDate(date) }
                                            val shiftedInClasses = attendance.filter { it.status == "shifted" && it.shiftedToDate == dateStr }
                                                .mapNotNull { attRecord ->
                                                    val originalSession = classes.find { it.id == attRecord.classId } ?: return@mapNotNull null
                                                    val shiftedDay = date.dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, Locale.US)
                                                    ClassSession(
                                                        id = originalSession.id,
                                                        courseId = originalSession.courseId,
                                                        dayOfWeek = shiftedDay,
                                                        startTime = attRecord.shiftedStartTime ?: originalSession.startTime,
                                                        endTime = attRecord.shiftedEndTime ?: originalSession.endTime,
                                                        room = attRecord.shiftedRoom ?: originalSession.room,
                                                        semesterId = originalSession.semesterId,
                                                        isExtra = originalSession.isExtra,
                                                        extraDate = originalSession.extraDate,
                                                        repeatMode = originalSession.repeatMode
                                                    )
                                                }
                                            (activeClasses + shiftedInClasses).distinctBy { "${it.id}_${it.startTime}_${it.dayOfWeek}" }
                                        } else {
                                            emptyList()
                                        }

                                        val dayExams = exams.filter { it.examDate == dateStr }
                                        val dayTimedTasks = if (showTasksOnTimetable) {
                                            tasks.filter { it.dueDate == dateStr && !it.dueTime.isNullOrBlank() }
                                        } else emptyList()

                                        val dayGridItems = remember(dayClasses, dayExams, dayTimedTasks) {
                                            buildList {
                                                dayClasses.forEach { session ->
                                                    val sMin = timeToMinutes(session.startTime)
                                                    val eMin = timeToMinutes(session.endTime)
                                                    if (sMin >= 0 && eMin > sMin) {
                                                        add(WeekGridItem.SessionItem(session, "cls_${session.id}_${session.startTime}", sMin, eMin))
                                                    }
                                                }
                                                dayExams.forEach { exam ->
                                                    val sMin = timeToMinutes(exam.examTime.ifBlank { "10:00" })
                                                    if (sMin >= 0) {
                                                        add(WeekGridItem.ExamItem(exam, "exam_${exam.id}", sMin, sMin + 45))
                                                    }
                                                }
                                                dayTimedTasks.forEach { task ->
                                                    val sMin = timeToMinutes(task.dueTime!!)
                                                    if (sMin >= 0) {
                                                        add(WeekGridItem.TaskItem(task, "task_${task.id}", sMin, sMin + 30))
                                                    }
                                                }
                                            }
                                        }

                                        val placedItems = remember(dayGridItems) { layoutWeekDayItems(dayGridItems) }
                                        val dayHolidays = holidays.filter { it.date == dateStr }
                                        val isHolidayDay = dayHolidays.isNotEmpty()
                                        val isAcademicHolidayDay = dayHolidays.any { it.isAcademic }

                                        placedItems.forEach { placed ->
                                            val startOffsetMin = (placed.item.startMin - startHour * 60).coerceAtLeast(0)
                                            val durationMin = (placed.item.endMin - placed.item.startMin).coerceAtLeast(22)
                                            val baseCardWidth = columnWidth - 4.dp
                                            val colWidth = baseCardWidth / placed.laneCount
                                            val leftOffset = columnWidth * dayIndex + 2.dp + (colWidth * placed.columnIndex)
                                            val cardY = (startOffsetMin.toFloat() / 60f * hourHeight.value).dp
                                            val cardHeight = (durationMin.toFloat() / 60f * hourHeight.value).dp
                                            val isCompactBlock = numDays > 3 || placed.laneCount > 1
                                            val cornerRadius = if (isCompactBlock) 7.dp else 11.dp

                                            when (val gridItem = placed.item) {
                                                is WeekGridItem.SessionItem -> {
                                                    val session = gridItem.session
                                                    val associatedCourse = courses.find { it.id == session.courseId }
                                                    val courseColor = try {
                                                        Color(android.graphics.Color.parseColor(associatedCourse?.color))
                                                    } catch (_: Exception) {
                                                        WaterBlue
                                                    }
                                                    val attendanceRecord = attendance.find { it.classId == session.id && it.date == dateStr }
                                                    val shiftedInRecord = attendance.find { it.classId == session.id && it.shiftedToDate == dateStr && it.status == "shifted" }
                                                    val isShiftedAway = attendanceRecord?.status == "shifted"
                                                    val isShiftedIn = shiftedInRecord != null
                                                    val dimmed = isAcademicHolidayDay || isShiftedAway
                                                    val blockTint = if (isShiftedIn || isShiftedAway) NeonPurple else courseColor
                                                    val fillAlpha = if (dimmed) 0.14f else 0.28f
                                                    val borderCol = when {
                                                        isAcademicHolidayDay -> NeonOrange.copy(alpha = 0.55f)
                                                        isHolidayDay -> NeonGreen.copy(alpha = 0.55f)
                                                        isShiftedAway || isShiftedIn -> NeonPurple.copy(alpha = 0.65f)
                                                        else -> blockTint.copy(alpha = if (isDark) 0.45f else 0.40f)
                                                    }

                                                    Row(
                                                        modifier = Modifier
                                                            .offset(x = leftOffset, y = cardY)
                                                            .width(colWidth)
                                                            .height(cardHeight)
                                                            .clip(RoundedCornerShape(cornerRadius))
                                                            .background(blockTint.copy(alpha = fillAlpha))
                                                            .border(0.8.dp, borderCol, RoundedCornerShape(cornerRadius))
                                                            .clickable { selectedClassContext = session to dateStr }
                                                            .then(if (dimmed) Modifier.graphicsLayer(alpha = 0.55f) else Modifier),
                                                        verticalAlignment = Alignment.Top
                                                    ) {
                                                        if (!isCompactBlock) {
                                                            Box(
                                                                modifier = Modifier
                                                                    .padding(start = 5.dp, top = 6.dp, bottom = 6.dp)
                                                                    .width(3.5.dp)
                                                                    .fillMaxHeight()
                                                                    .clip(RoundedCornerShape(2.dp))
                                                                    .background(blockTint)
                                                            )
                                                        }
                                                        Column(
                                                            modifier = Modifier
                                                                .weight(1f)
                                                                .fillMaxHeight()
                                                                .padding(if (isCompactBlock) 4.dp else if (numDays == 3) 6.dp else 8.dp),
                                                            verticalArrangement = Arrangement.spacedBy(if (isCompactBlock) 1.5.dp else 2.dp)
                                                        ) {
                                                            val titleText = if (numDays == 1) {
                                                                associatedCourse?.name?.takeIf { it.isNotBlank() } ?: associatedCourse?.shortName ?: "Class"
                                                            } else {
                                                                associatedCourse?.shortName?.takeIf { it.isNotBlank() } ?: "CLASS"
                                                            }
                                                            Text(
                                                                text = titleText,
                                                                color = TextPrimary,
                                                                fontSize = if (isCompactBlock) 10.sp else 11.5.sp,
                                                                lineHeight = if (isCompactBlock) 11.sp else 13.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                textDecoration = if (dimmed) TextDecoration.LineThrough else TextDecoration.None,
                                                                maxLines = if (isCompactBlock) 1 else 2,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                            val classRoom = session.room?.takeIf { it.isNotBlank() } ?: associatedCourse?.room?.takeIf { it.isNotBlank() }
                                                            if (!isCompactBlock && cardHeight >= 36.dp) {
                                                                val meta = buildString {
                                                                    append("${session.startTime}–${session.endTime}")
                                                                    if (!classRoom.isNullOrBlank()) append(" • $classRoom")
                                                                }
                                                                Text(
                                                                    text = meta,
                                                                    color = TextPrimary.copy(alpha = 0.80f),
                                                                    fontSize = 10.sp,
                                                                    fontWeight = FontWeight.SemiBold,
                                                                    maxLines = 1,
                                                                    overflow = TextOverflow.Ellipsis
                                                                )
                                                            } else if (!classRoom.isNullOrBlank() && cardHeight >= 30.dp) {
                                                                Text(
                                                                    text = classRoom,
                                                                    color = TextPrimary.copy(alpha = 0.78f),
                                                                    fontSize = 8.5.sp,
                                                                    fontWeight = FontWeight.Medium,
                                                                    maxLines = 1,
                                                                    overflow = TextOverflow.Ellipsis
                                                                )
                                                            }
                                                        }
                                                    }
                                                }

                                                is WeekGridItem.ExamItem -> {
                                                    val exam = gridItem.exam
                                                    val examCourse = courses.find { it.id == exam.courseId }
                                                    val examAccent = if (exam.isCompleted) NeonGreen else NeonOrange
                                                    Row(
                                                        modifier = Modifier
                                                            .offset(x = leftOffset, y = cardY)
                                                            .width(colWidth)
                                                            .height(cardHeight)
                                                            .clip(RoundedCornerShape(cornerRadius))
                                                            .background(examAccent.copy(alpha = if (exam.isCompleted) 0.14f else 0.28f))
                                                            .border(0.9.dp, examAccent.copy(alpha = 0.65f), RoundedCornerShape(cornerRadius))
                                                            .clickable { selectedExamForDetail = exam },
                                                        verticalAlignment = Alignment.Top
                                                    ) {
                                                        if (!isCompactBlock) {
                                                            Box(
                                                                modifier = Modifier
                                                                    .padding(start = 5.dp, top = 6.dp, bottom = 6.dp)
                                                                    .width(3.5.dp)
                                                                    .fillMaxHeight()
                                                                    .clip(RoundedCornerShape(2.dp))
                                                                    .background(examAccent)
                                                            )
                                                        }
                                                        Column(
                                                            modifier = Modifier
                                                                .weight(1f)
                                                                .fillMaxHeight()
                                                                .padding(if (isCompactBlock) 4.dp else 6.dp),
                                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                                        ) {
                                                            Text(
                                                                text = if (isCompactBlock) (examCourse?.shortName ?: "EXAM") else "${examCourse?.shortName?.let { "$it: " } ?: ""}${exam.title}",
                                                                color = TextPrimary,
                                                                fontSize = if (isCompactBlock) 9.5.sp else 11.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                textDecoration = if (exam.isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                                                                maxLines = if (isCompactBlock) 1 else 2,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                            if (isCompactBlock && cardHeight >= 30.dp) {
                                                                Text(
                                                                    text = exam.title,
                                                                    color = TextPrimary.copy(alpha = 0.85f),
                                                                    fontSize = 8.5.sp,
                                                                    maxLines = 1,
                                                                    overflow = TextOverflow.Ellipsis
                                                                )
                                                            }
                                                        }
                                                    }
                                                }

                                                is WeekGridItem.TaskItem -> {
                                                    val task = gridItem.task
                                                    val taskCourse = courses.find { it.id == task.courseId }
                                                    val isDone = task.status.equals("completed", ignoreCase = true)
                                                    val isOverdue = !isDone && task.dueDate?.let {
                                                        try { LocalDate.parse(it).isBefore(LocalDate.now()) } catch (_: Exception) { false }
                                                    } == true
                                                    val taskColor = when {
                                                        isDone -> NeonGreen
                                                        isOverdue -> NeonRed
                                                        else -> try {
                                                            Color(android.graphics.Color.parseColor(taskCourse?.color))
                                                        } catch (_: Exception) {
                                                            NeonOrange
                                                        }
                                                    }
                                                    Row(
                                                        modifier = Modifier
                                                            .offset(x = leftOffset, y = cardY)
                                                            .width(colWidth)
                                                            .height(cardHeight)
                                                            .clip(RoundedCornerShape(cornerRadius))
                                                            .background(taskColor.copy(alpha = if (isDone) 0.14f else 0.28f))
                                                            .border(0.7.dp, taskColor.copy(alpha = 0.55f), RoundedCornerShape(cornerRadius))
                                                            .clickable { selectedTaskForDetail = task },
                                                        verticalAlignment = Alignment.Top
                                                    ) {
                                                        if (!isCompactBlock) {
                                                            Box(
                                                                modifier = Modifier
                                                                    .padding(start = 5.dp, top = 6.dp, bottom = 6.dp)
                                                                    .width(3.5.dp)
                                                                    .fillMaxHeight()
                                                                    .clip(RoundedCornerShape(2.dp))
                                                                    .background(taskColor)
                                                            )
                                                        }
                                                        Column(
                                                            modifier = Modifier
                                                                .weight(1f)
                                                                .fillMaxHeight()
                                                                .padding(if (isCompactBlock) 4.dp else 6.dp),
                                                            verticalArrangement = Arrangement.spacedBy(1.5.dp)
                                                        ) {
                                                            Text(
                                                                text = if (isCompactBlock) (taskCourse?.shortName ?: "TASK") else task.title,
                                                                color = TextPrimary,
                                                                fontSize = if (isCompactBlock) 9.5.sp else 11.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                textDecoration = if (isDone) TextDecoration.LineThrough else TextDecoration.None,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                            if (isCompactBlock && cardHeight >= 28.dp) {
                                                                Text(
                                                                    text = task.title,
                                                                    color = TextPrimary.copy(alpha = 0.85f),
                                                                    fontSize = 8.5.sp,
                                                                    maxLines = 1,
                                                                    overflow = TextOverflow.Ellipsis
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    // Pulsing Neon Live Time Laser Line
                                    val now = LocalTime.now()
                                    val totalCurrentMin = now.hour * 60 + now.minute - (startHour * 60)
                                    if (totalCurrentMin in 0..(totalHours * 60)) {
                                        val trackerY = (totalCurrentMin.toFloat() / 60f * hourHeight.value).dp
                                        val todayIndex = targetWeekDays.indexOfFirst { it.second.isEqual(LocalDate.now()) }
                                        if (todayIndex != -1) {
                                            val leftOffset = columnWidth * todayIndex
                                            Box(
                                                modifier = Modifier
                                                    .offset(x = leftOffset, y = trackerY - 2.dp)
                                                    .width(columnWidth)
                                                    .height(6.dp)
                                                    .zIndex(6f),
                                                contentAlignment = Alignment.CenterStart
                                            ) {
                                                // Current Time Indicator Line matching iOS red time bar
                                                val liveLineRed = if (isDark) Color(0xFFFF453A) else Color(0xFFFF3B30)
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(2.dp)
                                                        .background(
                                                            Brush.horizontalGradient(
                                                                listOf(
                                                                    liveLineRed,
                                                                    liveLineRed.copy(alpha = 0.72f)
                                                                )
                                                            )
                                                        )
                                                )
                                                // Glowing Core Pulse Dot
                                                Box(
                                                    modifier = Modifier
                                                        .size(8.dp)
                                                        .clip(CircleShape)
                                                        .background(liveLineRed)
                                                        .border(1.5.dp, Color.White, CircleShape)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
}

        // Frosted Glass Header Overlay
        val currentDisplayedMonth = remember(monthPagerState.currentPage) {
            baseYearMonth.plusMonths((monthPagerState.currentPage - 5000).toLong())
        }
        val headerTitle = when (currentViewMode) {
            ScheduleViewMode.MONTH -> {
                currentDisplayedMonth.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.US))
            }
            ScheduleViewMode.DAY_1 -> {
                val displayedDay = baseDate.plusDays((dayPagerState.currentPage - 5000).toLong())
                displayedDay.format(DateTimeFormatter.ofPattern("EEEE, d MMM", Locale.US))
            }
            ScheduleViewMode.DAY_3 -> "3-Day Schedule"
            ScheduleViewMode.WEEK -> "Week Schedule"
        }

        val currentViewIcon = when (currentViewMode) {
            ScheduleViewMode.DAY_1 -> Icons.Default.CalendarToday
            ScheduleViewMode.DAY_3 -> AppIcons.Rows
            ScheduleViewMode.WEEK -> AppIcons.Calendar
            ScheduleViewMode.MONTH -> Icons.Default.CalendarMonth
        }

        val isNotCurrentPeriod = when (currentViewMode) {
            ScheduleViewMode.DAY_1 -> dayPagerState.currentPage != 5000
            ScheduleViewMode.DAY_3 -> threeDayPagerState.currentPage != 5000 || !threeDayBaseDate.isEqual(LocalDate.now())
            ScheduleViewMode.WEEK -> weekPagerState.currentPage != 5000
            ScheduleViewMode.MONTH -> monthPagerState.currentPage != 5000
        }

        val weekHeaderPillShape = remember { Capsule() }
        val weekPillTint = if (isDark) Color(0xFF1C1C1E).copy(alpha = 0.56f) else Color.White.copy(alpha = 0.74f)
        val weekPillBorder = Brush.linearGradient(
            if (isDark) listOf(Color.White.copy(alpha = 0.34f), Color.White.copy(alpha = 0.08f))
            else listOf(Color.White.copy(alpha = 0.92f), Color.Black.copy(alpha = 0.08f))
        )

        LiquidHeader(
            title = headerTitle,
            hazeState = localHazeState,
            backdrop = combinedBackdrop,
            actions = {
                if (isNotCurrentPeriod) {
                    Box(
                        modifier = Modifier
                            .height(34.dp)
                            .drawBackdrop(
                                backdrop = combinedBackdrop,
                                shape = { weekHeaderPillShape },
                                effects = {
                                    vibrancy()
                                    blur(14f.dp.toPx())
                                    lens(7f.dp.toPx(), 14f.dp.toPx())
                                },
                                highlight = { Highlight.Plain },
                                onDrawSurface = { drawRect(weekPillTint) }
                            )
                            .clip(weekHeaderPillShape)
                            .border(0.8.dp, weekPillBorder, weekHeaderPillShape)
                            .clickable {
                                coroutineScope.launch {
                                    val springSpec = spring<Float>(
                                        dampingRatio = Spring.DampingRatioLowBouncy,
                                        stiffness = Spring.StiffnessMediumLow
                                    )
                                    when (currentViewMode) {
                                        ScheduleViewMode.DAY_1 -> dayPagerState.animateScrollToPage(5000, animationSpec = springSpec)
                                        ScheduleViewMode.DAY_3 -> {
                                            threeDayBaseDate = LocalDate.now()
                                            focusedDate = LocalDate.now()
                                            threeDayPagerState.animateScrollToPage(5000, animationSpec = springSpec)
                                        }
                                        ScheduleViewMode.WEEK -> weekPagerState.animateScrollToPage(5000, animationSpec = springSpec)
                                        ScheduleViewMode.MONTH -> monthPagerState.animateScrollToPage(5000, animationSpec = springSpec)
                                    }
                                }
                            }
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Today",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = InterFontFamily,
                            color = if (isDark) Color(0xFF0A84FF) else Color(0xFF007AFF)
                        )
                    }
                }

                // View Mode Selector Pill — iOS 26/27 Liquid Glass capsule `[📅 Week ⌄]`
                Box(
                    modifier = Modifier
                        .height(34.dp)
                        .onGloballyPositioned { coords -> viewMenuAnchorBounds = coords.boundsInWindow() }
                        .drawBackdrop(
                            backdrop = combinedBackdrop,
                            shape = { weekHeaderPillShape },
                            effects = {
                                vibrancy()
                                blur(14f.dp.toPx())
                                lens(7f.dp.toPx(), 14f.dp.toPx())
                            },
                            highlight = { Highlight.Plain },
                            onDrawSurface = { drawRect(weekPillTint) }
                        )
                        .clip(weekHeaderPillShape)
                        .border(0.8.dp, weekPillBorder, weekHeaderPillShape)
                        .clickable {
                            isViewMenuEffectActive = true
                            showViewModeMenu = true
                        }
                        .padding(horizontal = 11.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = currentViewIcon,
                            contentDescription = "Switch View Mode",
                            tint = if (isDark) Color.White else Color(0xFF0B0F16),
                            modifier = Modifier.size(14.5.dp)
                        )
                        Text(
                            text = currentViewMode.title,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = InterFontFamily,
                            color = if (isDark) Color.White else Color(0xFF0B0F16)
                        )
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = null,
                            tint = TextSecondary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        )

        // View Mode Context Menu
        LiquidContextMenu(
            visible = showViewModeMenu,
            onDismissRequest = { showViewModeMenu = false },
            onDismissFinished = { isViewMenuEffectActive = false },
            items = listOf(
                ScheduleViewMode.DAY_1 to "1 Day",
                ScheduleViewMode.DAY_3 to "3 Days",
                ScheduleViewMode.WEEK to "Week",
                ScheduleViewMode.MONTH to "Month"
            ),
            leadingIcons = mapOf(
                ScheduleViewMode.DAY_1 to Icons.Default.CalendarToday,
                ScheduleViewMode.DAY_3 to AppIcons.Columns,
                ScheduleViewMode.WEEK to AppIcons.Calendar,
                ScheduleViewMode.MONTH to Icons.Default.CalendarMonth
            ),
            selectedItem = currentViewMode,
            onItemSelected = { selectedMode ->
                if (selectedMode != currentViewMode) {
                    if (selectedMode == ScheduleViewMode.DAY_3) {
                        threeDayBaseDate = focusedDate
                        coroutineScope.launch {
                            threeDayPagerState.scrollToPage(5000)
                        }
                    } else {
                        val targetPage = getPageForDate(selectedMode, focusedDate)
                        coroutineScope.launch {
                            when (selectedMode) {
                                ScheduleViewMode.DAY_1 -> dayPagerState.scrollToPage(targetPage)
                                ScheduleViewMode.DAY_3 -> threeDayPagerState.scrollToPage(targetPage)
                                ScheduleViewMode.WEEK -> weekPagerState.scrollToPage(targetPage)
                                ScheduleViewMode.MONTH -> monthPagerState.scrollToPage(targetPage)
                            }
                        }
                    }
                    currentViewMode = selectedMode
                }
                showViewModeMenu = false
            },
            originContent = {
                Icon(
                    imageVector = currentViewIcon,
                    contentDescription = null,
                    tint = if (isDark) Color.White else Color(0xFF0B0F16),
                    modifier = Modifier.size(20.dp)
                )
            },
            anchorBounds = viewMenuAnchorBounds,
            backdrop = combinedBackdrop,
            width = 160.dp
        )

        CompositionLocalProvider(
            LocalBackdrop provides screenBackdrop
        ) {
        // ---------------------------------------------------------------------------
        // Premium Glass Dialog for Class Details with 1-Tap Attendance
        // ---------------------------------------------------------------------------
        selectedClassContext?.let { (activeClass, activeDateStr) ->
            val associatedCourse = courses.find { it.id == activeClass.courseId }
            val courseColor = try {
                Color(android.graphics.Color.parseColor(associatedCourse?.color))
            } catch (e: Exception) {
                WaterBlue
            }
            val attendanceRecord = attendance.find { it.classId == activeClass.id && it.date == activeDateStr }
            val isPresent = attendanceRecord?.status.equals("present", ignoreCase = true) || attendanceRecord?.status.equals("attended", ignoreCase = true)
            val isAbsent = attendanceRecord?.status.equals("absent", ignoreCase = true)
            val isShifted = attendanceRecord?.status.equals("shifted", ignoreCase = true)

            val holidayOnDate = holidays.find { it.date == activeDateStr }
            val isAcademicHolidayOnDate = holidayOnDate?.isAcademic == true

            LiquidDialog(
                visible = true,
                onDismissRequest = { selectedClassContext = null },
                title = associatedCourse?.name?.takeIf { it.isNotBlank() } ?: "Class Session",
                backdrop = combinedBackdrop
            ) {
                val isDarkDialog = ThemeState.isDark
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (holidayOnDate != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background((if (isAcademicHolidayOnDate) NeonOrange else WaterBlue).copy(alpha = 0.14f))
                                .border(1.dp, (if (isAcademicHolidayOnDate) NeonOrange else WaterBlue).copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                                .padding(horizontal = 12.dp, vertical = 9.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(if (isAcademicHolidayOnDate) "🏖️" else "🎉", fontSize = 16.sp)
                                    Column {
                                        Text(
                                            text = holidayOnDate.reason,
                                            color = if (isAcademicHolidayOnDate) NeonOrange else WaterBlue,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = if (isAcademicHolidayOnDate) "Academic Holiday • Classes Suspended" else "Occasion / Festival",
                                            color = TextSecondary,
                                            fontSize = 10.5.sp
                                        )
                                    }
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(if (ThemeState.isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.06f))
                                            .clickable {
                                                holidayToEdit = holidayOnDate
                                                showHolidayDialog = true
                                                selectedClassContext = null
                                            }
                                            .padding(horizontal = 9.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            text = "Edit",
                                            color = TextPrimary,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }

                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(WarnSalmon.copy(alpha = 0.15f))
                                            .clickable {
                                                pendingDeleteHoliday = holidayOnDate
                                                selectedClassContext = null
                                            }
                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            text = "Delete",
                                            color = WarnSalmon,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Subtitle & Status Badge Bar
                    val isNonWeekly = activeClass.repeatMode != "weekly" || activeClass.isExtra
                    val repeatLabel = if (activeClass.repeatMode == "once" || activeClass.isExtra) "✦ Extra Class" else "✦ ${activeClass.repeatMode.replaceFirstChar { it.uppercase() }}"
                    val courseSub = if (isNonWeekly) repeatLabel else (associatedCourse?.shortName?.takeIf { it.isNotBlank() } ?: activeClass.dayOfWeek.replaceFirstChar { it.uppercase() })

                    val (statusBadgeText, statusBadgeColor) = when {
                        isAcademicHolidayOnDate -> "HOLIDAY" to NeonOrange
                        isPresent -> "PRESENT" to Color(0xFF30D158)
                        isAbsent -> "ABSENT" to Color(0xFFFF453A)
                        isShifted -> "SHIFTED" to NeonPurple
                        else -> "UNMARKED" to TextSecondary
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "$courseSub • $activeDateStr",
                            color = if (isNonWeekly) Color(0xFF30B0C7) else TextSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(statusBadgeColor.copy(alpha = 0.16f))
                                .border(1.dp, statusBadgeColor.copy(alpha = 0.35f), CircleShape)
                                .padding(horizontal = 9.dp, vertical = 3.5.dp)
                        ) {
                            Text(
                                text = statusBadgeText,
                                color = statusBadgeColor,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    // Info Chips Grid
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // Pill 1: Time
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(CircleShape)
                                    .background(if (isDarkDialog) Color.White.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.035f))
                                    .border(1.dp, if (isDarkDialog) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.08f), CircleShape)
                                    .padding(horizontal = 14.dp, vertical = 9.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Schedule,
                                        contentDescription = null,
                                        tint = if (isDarkDialog) Color.White else Color.Black,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "${activeClass.startTime} – ${activeClass.endTime}",
                                        color = TextPrimary,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1
                                    )
                                }
                            }

                            // Pill 2: Classroom
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(CircleShape)
                                    .background(if (isDarkDialog) Color.White.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.035f))
                                    .border(1.dp, if (isDarkDialog) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.08f), CircleShape)
                                    .padding(horizontal = 14.dp, vertical = 9.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Room,
                                        contentDescription = null,
                                        tint = if (isDarkDialog) Color.White else Color.Black,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    val roomStr = activeClass.room?.takeIf { it.isNotBlank() } ?: associatedCourse?.room?.takeIf { it.isNotBlank() } ?: "Not set"
                                    Text(
                                        text = roomStr,
                                        color = TextPrimary,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // Pill 3: Day of Week
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(CircleShape)
                                    .background(if (isDarkDialog) Color.White.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.035f))
                                    .border(1.dp, if (isDarkDialog) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.08f), CircleShape)
                                    .padding(horizontal = 14.dp, vertical = 9.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CalendarToday,
                                        contentDescription = null,
                                        tint = if (isDarkDialog) Color.White else Color.Black,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    val formattedDay = activeClass.dayOfWeek.replaceFirstChar { it.uppercase() }
                                    Text(
                                        text = formattedDay,
                                        color = TextPrimary,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1
                                    )
                                }
                            }

                            // Pill 4: Instructor / Credits
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(CircleShape)
                                    .background(if (isDarkDialog) Color.White.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.035f))
                                    .border(1.dp, if (isDarkDialog) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.08f), CircleShape)
                                    .padding(horizontal = 14.dp, vertical = 9.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Person,
                                        contentDescription = null,
                                        tint = if (isDarkDialog) Color.White else Color.Black,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    val profStr = associatedCourse?.professor?.takeIf { it.isNotBlank() } ?: "${associatedCourse?.credits ?: 3} Credits"
                                    Text(
                                        text = profStr,
                                        color = TextPrimary,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    // 1-Tap Attendance Quick Action Buttons
                    if (!isAcademicHolidayOnDate) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            LiquidDialogButton(
                                text = if (isPresent) "✓ Present" else "Mark Present",
                                onClick = {
                                    viewModel.markAttendance(activeClass, activeDateStr, "present")
                                },
                                isPrimary = isPresent,
                                accentColor = Color(0xFF30D158),
                                modifier = Modifier.weight(1f)
                            )
                            LiquidDialogButton(
                                text = if (isAbsent) "✕ Absent" else "Mark Absent",
                                onClick = {
                                    viewModel.markAttendance(activeClass, activeDateStr, "absent")
                                },
                                isPrimary = isAbsent,
                                accentColor = Color(0xFFFF453A),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isDarkDialog) Color.White.copy(alpha = 0.05f) else Color.Black.copy(alpha = 0.035f))
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Classes are suspended for this holiday",
                                color = TextSecondary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }

                    // Action Buttons Row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (activeClass.repeatMode == "once" || activeClass.isExtra) {
                            LiquidDialogButton(
                                text = "Delete Class",
                                onClick = {
                                    pendingDeleteClass = activeClass
                                    selectedClassContext = null
                                },
                                accentColor = NeonRed,
                                modifier = Modifier.weight(1.1f)
                            )
                        }
                        LiquidDialogButton(
                            text = "Cancel",
                            onClick = { selectedClassContext = null },
                            modifier = Modifier.weight(1f)
                        )
                        LiquidDialogButton(
                            text = "View Course",
                            onClick = {
                                val cId = activeClass.courseId
                                selectedClassContext = null
                                onCourseClick(cId)
                            },
                            isPrimary = true,
                            accentColor = courseColor,
                            modifier = Modifier.weight(1.3f)
                        )
                    }
                }
            }
        }

        // ---------------------------------------------------------------------------
        // Exam Details Glass Dialog
        // ---------------------------------------------------------------------------
        selectedExamForDetail?.let { activeExam ->
            ExamDetailsLiquidDialog(
                exam = activeExam,
                courses = courses,
                onDismissRequest = { selectedExamForDetail = null },
                onToggleCompleted = { viewModel.toggleExamCompleted(activeExam) },
                onDelete = {
                    selectedExamForDetail = null
                    pendingDeleteExam = activeExam
                }
            )
        }
        selectedTaskForDetail?.let { activeTask ->
            val taskCourse = courses.find { it.id == activeTask.courseId }
            val isCompleted = activeTask.status.equals("completed", ignoreCase = true)
            val accentColor = if (isCompleted) NeonGreen else NeonPink
            val isDarkTaskDialog = ThemeState.isDark

            LiquidDialog(
                visible = true,
                onDismissRequest = { selectedTaskForDetail = null },
                title = activeTask.title,
                avoidNavBar = true,
                backdrop = combinedBackdrop
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            if (taskCourse != null) {
                                Text(
                                    text = taskCourse.name,
                                    color = TextSecondary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(accentColor.copy(alpha = 0.15f))
                                .border(1.dp, accentColor.copy(alpha = 0.35f), CircleShape)
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = if (isCompleted) "COMPLETED" else "PENDING",
                                color = accentColor,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Due Date chip
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(32.dp))
                                .background(if (isDarkTaskDialog) Color.White.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.035f))
                                .border(1.dp, if (isDarkTaskDialog) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.08f), RoundedCornerShape(32.dp))
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(Icons.Default.Event, null, tint = if (isDarkTaskDialog) Color.White else Color.Black, modifier = Modifier.size(13.dp))
                                    Text("DUE DATE", color = TextSecondary, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                                }
                                Text(activeTask.dueDate ?: "No Date", color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }

                        // Due Time chip
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(32.dp))
                                .background(if (isDarkTaskDialog) Color.White.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.035f))
                                .border(1.dp, if (isDarkTaskDialog) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.08f), RoundedCornerShape(32.dp))
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(Icons.Default.Schedule, null, tint = if (isDarkTaskDialog) Color.White else Color.Black, modifier = Modifier.size(13.dp))
                                    Text("DUE TIME", color = TextSecondary, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                                }
                                Text(activeTask.dueTime ?: "All Day", color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    // Action Buttons
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LiquidDialogButton(
                            text = "Delete",
                            onClick = {
                                pendingDeleteTask = activeTask
                                selectedTaskForDetail = null
                            },
                            accentColor = NeonRed,
                            modifier = Modifier.weight(0.9f)
                        )
                        LiquidDialogButton(
                            text = "Close",
                            onClick = { selectedTaskForDetail = null },
                            modifier = Modifier.weight(0.9f)
                        )
                        LiquidDialogButton(
                            text = if (isCompleted) "Pending" else "Complete",
                            onClick = {
                                viewModel.toggleTaskStatus(activeTask)
                                selectedTaskForDetail = null
                            },
                            isPrimary = true,
                            accentColor = accentColor,
                            modifier = Modifier.weight(1.2f)
                        )
                    }
                }
            }
        }

        if (showHolidayDialog) {
            AddHolidayLiquidDialog(
                visible = true,
                holidays = holidays,
                initialHoliday = holidayToEdit,
                onDismissRequest = {
                    showHolidayDialog = false
                    holidayToEdit = null
                },
                onAddHoliday = { date, reason, isAcademic ->
                    viewModel.addHoliday(date, reason, isAcademic)
                    showHolidayDialog = false
                    holidayToEdit = null
                },
                onUpdateHoliday = { holiday ->
                    viewModel.updateHoliday(holiday)
                    showHolidayDialog = false
                    holidayToEdit = null
                },
                onRemoveHoliday = { holiday ->
                    viewModel.removeHoliday(holiday)
                    if (holidayToEdit?.id == holiday.id) {
                        showHolidayDialog = false
                        holidayToEdit = null
                    }
                },
                backdrop = combinedBackdrop
            )
        }

        pendingDeleteClass?.let { target ->
            LiquidDeleteConfirmationDialog(
                title = "Delete Extra Class?",
                message = "Remove this extra class session from your timetable?",
                onConfirm = { viewModel.deleteClassSession(target) },
                onDismiss = { pendingDeleteClass = null }
            )
        }

        pendingDeleteExam?.let { target ->
            LiquidDeleteConfirmationDialog(
                title = "Delete Exam?",
                message = "Are you sure you want to delete \"${target.title}\"? This action cannot be undone.",
                onConfirm = { viewModel.deleteExam(target) },
                onDismiss = { pendingDeleteExam = null }
            )
        }

        pendingDeleteTask?.let { target ->
            LiquidDeleteConfirmationDialog(
                title = "Delete Task?",
                message = "Are you sure you want to delete \"${target.title}\"? This action cannot be undone.",
                onConfirm = { viewModel.deleteTask(target) },
                onDismiss = { pendingDeleteTask = null }
            )
        }

        pendingDeleteHoliday?.let { target ->
            LiquidDeleteConfirmationDialog(
                title = "Delete Holiday?",
                message = "Remove \"${target.reason}\" from your calendar?",
                onConfirm = { viewModel.removeHoliday(target) },
                onDismiss = { pendingDeleteHoliday = null }
            )
        }
        }
    }
}

private sealed interface WeekGridItem {
    val id: String
    val startMin: Int
    val endMin: Int

    data class SessionItem(
        val session: ClassSession,
        override val id: String,
        override val startMin: Int,
        override val endMin: Int
    ) : WeekGridItem

    data class ExamItem(
        val exam: Exam,
        override val id: String,
        override val startMin: Int,
        override val endMin: Int
    ) : WeekGridItem

    data class TaskItem(
        val task: Task,
        override val id: String,
        override val startMin: Int,
        override val endMin: Int
    ) : WeekGridItem
}

private data class WeekPlacedItem(
    val item: WeekGridItem,
    val columnIndex: Int,
    val laneCount: Int
)

private fun layoutWeekDayItems(items: List<WeekGridItem>): List<WeekPlacedItem> {
    if (items.isEmpty()) return emptyList()
    val sorted = items.sortedWith(compareBy<WeekGridItem>({ it.startMin }, { it.endMin }, { it.id }))
    val result = mutableListOf<WeekPlacedItem>()

    val clusters = mutableListOf<List<WeekGridItem>>()
    var currentCluster = mutableListOf<WeekGridItem>()
    var clusterEnd = Int.MIN_VALUE

    for (item in sorted) {
        if (currentCluster.isEmpty()) {
            currentCluster.add(item)
            clusterEnd = item.endMin
        } else if (item.startMin < clusterEnd) {
            currentCluster.add(item)
            clusterEnd = maxOf(clusterEnd, item.endMin)
        } else {
            clusters.add(currentCluster)
            currentCluster = mutableListOf(item)
            clusterEnd = item.endMin
        }
    }
    if (currentCluster.isNotEmpty()) {
        clusters.add(currentCluster)
    }

    for (cluster in clusters) {
        val laneEnds = mutableListOf<Int>()
        val assigned = mutableListOf<Pair<WeekGridItem, Int>>()
        for (item in cluster) {
            var laneIndex = -1
            for (i in laneEnds.indices) {
                if (laneEnds[i] <= item.startMin) {
                    laneIndex = i
                    laneEnds[i] = item.endMin
                    break
                }
            }
            if (laneIndex == -1) {
                laneIndex = laneEnds.size
                laneEnds.add(item.endMin)
            }
            assigned.add(item to laneIndex)
        }
        val laneCount = laneEnds.size.coerceAtLeast(1)
        for ((item, laneIdx) in assigned) {
            result.add(WeekPlacedItem(item = item, columnIndex = laneIdx, laneCount = laneCount))
        }
    }

    return result
}

private fun timeToMinutes(timeStr: String): Int {
    return try {
        val cleanTime = timeStr.trim()
        val parts = cleanTime.split(":")
        var hours = parts[0].toInt()

        val secondPart = parts[1]
        val minutes = secondPart.filter { it.isDigit() }.toInt()

        if (cleanTime.contains("PM", ignoreCase = true)) {
            if (hours < 12) {
                hours += 12
            }
        } else if (cleanTime.contains("AM", ignoreCase = true)) {
            if (hours == 12) {
                hours = 0
            }
        }
        hours * 60 + minutes
    } catch (e: Exception) {
        0
    }
}

private fun captureAndShareScreenshot(context: Context, view: View, bounds: Rect?) {
    try {
        fun Context.findActivity(): Activity? = when (this) {
            is Activity -> this
            is ContextWrapper -> baseContext.findActivity()
            else -> null
        }

        val activity = context.findActivity()
        if (activity == null) {
            Toast.makeText(context, "Could not find Activity", Toast.LENGTH_SHORT).show()
            return
        }

        val window = activity.window

        val density = context.resources.displayMetrics.density
        val bottomBarHeightPx = (74 * density).toInt()
        val navBarInsets = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            view.rootWindowInsets?.getInsets(android.view.WindowInsets.Type.navigationBars())?.bottom ?: 0
        } else if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
            @Suppress("DEPRECATION")
            view.rootWindowInsets?.stableInsetBottom ?: 0
        } else {
            0
        }
        val cropBottomAmount = bottomBarHeightPx + navBarInsets

        val rect = if (bounds != null) {
            val cropBottom = (bounds.bottom - cropBottomAmount).toInt()
            android.graphics.Rect(
                bounds.left.toInt(),
                bounds.top.toInt(),
                bounds.right.toInt(),
                maxOf(bounds.top.toInt() + 10, cropBottom)
            )
        } else {
            val locationOfViewInWindow = IntArray(2)
            view.getLocationInWindow(locationOfViewInWindow)
            val fullHeight = view.height - cropBottomAmount
            android.graphics.Rect(
                locationOfViewInWindow[0],
                locationOfViewInWindow[1],
                locationOfViewInWindow[0] + view.width,
                locationOfViewInWindow[1] + maxOf(10, fullHeight)
            )
        }

        val width = rect.width()
        val height = rect.height()
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)

        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            PixelCopy.request(
                window,
                rect,
                bitmap,
                { copyResult ->
                    if (copyResult == PixelCopy.SUCCESS) {
                        saveAndShare(context, bitmap)
                    } else {
                        fallbackCaptureAndShare(context, view, bounds)
                    }
                },
                Handler(Looper.getMainLooper())
            )
        } else {
            fallbackCaptureAndShare(context, view, bounds)
        }
    } catch (e: Exception) {
        android.util.Log.e("WeekViewScreen", "Failed screenshot capture", e)
        fallbackCaptureAndShare(context, view, bounds)
    }
}

private fun fallbackCaptureAndShare(context: Context, view: View, bounds: Rect?) {
    try {
        val fullBitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(fullBitmap)
        view.draw(canvas)

        val density = context.resources.displayMetrics.density
        val bottomBarHeightPx = (74 * density).toInt()
        val navBarInsets = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            view.rootWindowInsets?.getInsets(android.view.WindowInsets.Type.navigationBars())?.bottom ?: 0
        } else if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
            @Suppress("DEPRECATION")
            view.rootWindowInsets?.stableInsetBottom ?: 0
        } else {
            0
        }
        val cropBottomAmount = bottomBarHeightPx + navBarInsets

        val croppedBitmap = if (bounds != null) {
            val cropBottom = (bounds.bottom - cropBottomAmount).toInt()
            val left = bounds.left.toInt().coerceIn(0, view.width - 1)
            val top = bounds.top.toInt().coerceIn(0, view.height - 1)
            val right = bounds.right.toInt().coerceIn(left + 1, view.width)
            val bottom = cropBottom.coerceIn(top + 1, view.height)
            Bitmap.createBitmap(fullBitmap, left, top, right - left, bottom - top)
        } else {
            val croppedHeight = (view.height - cropBottomAmount).coerceIn(1, view.height)
            Bitmap.createBitmap(fullBitmap, 0, 0, view.width, croppedHeight)
        }

        saveAndShare(context, croppedBitmap)
    } catch (e: Exception) {
        android.util.Log.e("WeekViewScreen", "Fallback capture failed", e)
        Toast.makeText(context, "Failed to capture schedule", Toast.LENGTH_SHORT).show()
    }
}

private fun saveAndShare(context: Context, bitmap: Bitmap) {
    try {
        val imageFile = File(context.cacheDir, "week_schedule.png")
        FileOutputStream(imageFile).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }

        val contentUri = FileProvider.getUriForFile(
            context,
            "com.anish18.classflow.fileprovider",
            imageFile
        )

        if (contentUri != null) {
            val shareIntent = Intent().apply {
                action = Intent.ACTION_SEND
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                putExtra(Intent.EXTRA_STREAM, contentUri)
                type = "image/png"
            }
            context.startActivity(Intent.createChooser(shareIntent, "Share Week Schedule"))
        }
    } catch (e: Exception) {
        android.util.Log.e("WeekViewScreen", "Failed saving or sharing screenshot", e)
        Toast.makeText(context, "Failed to share schedule image", Toast.LENGTH_SHORT).show()
    }
}
