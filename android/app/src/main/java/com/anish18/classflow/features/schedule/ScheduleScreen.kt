package com.anish18.classflow.features.schedule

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
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.core.content.FileProvider
import androidx.core.graphics.toColorInt
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.anish18.classflow.core.data.model.Attendance
import com.anish18.classflow.core.data.model.ClassSession
import com.anish18.classflow.core.data.model.Exam
import com.anish18.classflow.core.data.model.Holiday
import com.anish18.classflow.core.data.model.Task
import com.anish18.classflow.core.data.model.isActiveOnDate
import com.anish18.classflow.core.designsystem.components.*
import com.anish18.classflow.core.designsystem.glass.agsl.LiquidGlass
import com.anish18.classflow.core.designsystem.glass.agsl.components.LiquidGlassMenu
import com.anish18.classflow.core.designsystem.glass.agsl.components.LiquidGlassMenuItem
import com.anish18.classflow.core.designsystem.glass.agsl.components.liquidMenuAnchor
import com.anish18.classflow.core.designsystem.glass.agsl.components.liquidMenuItemReveal
import com.anish18.classflow.core.designsystem.glass.agsl.drawLiquidGlass
import com.anish18.classflow.core.designsystem.glass.agsl.effects.applyFloatingChromeGlass
import com.anish18.classflow.core.designsystem.glass.agsl.effects.floatingChromeDepthShadow
import com.anish18.classflow.core.designsystem.glass.agsl.effects.glassFallbackSpecular
import com.anish18.classflow.core.designsystem.glass.agsl.effects.glassFallbackSurfaceColor
import com.anish18.classflow.core.designsystem.glass.agsl.shapes.LiquidCapsule
import com.anish18.classflow.core.designsystem.glass.engine.backdrops.layerBackdrop
import com.anish18.classflow.core.designsystem.glass.engine.backdrops.rememberCombinedBackdrop
import com.anish18.classflow.core.designsystem.glass.engine.backdrops.rememberLayerBackdrop
import com.anish18.classflow.core.designsystem.glass.engine.drawBackdrop
import com.anish18.classflow.core.designsystem.glass.engine.effects.blur
import com.anish18.classflow.core.designsystem.glass.engine.effects.lens
import com.anish18.classflow.core.designsystem.glass.engine.effects.vibrancy
import com.anish18.classflow.core.designsystem.glass.engine.highlight.Highlight
import com.anish18.classflow.core.designsystem.glass.shapes.Capsule
import com.anish18.classflow.core.designsystem.icons.AppIcons
import com.anish18.classflow.core.designsystem.layout.LocalClassFlowLayoutSpec
import com.anish18.classflow.core.designsystem.theme.*
import com.anish18.classflow.features.deadlines.AddTaskLiquidDialog
import com.anish18.classflow.features.deadlines.ExamDetailsLiquidDialog
import com.anish18.classflow.features.holidays.AddHolidayLiquidDialog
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
import kotlinx.coroutines.launch

enum class ScheduleViewMode(val title: String, val daysCount: Int, val zoomLevel: Int) {
    DAY_1("1 Day", 1, 1),
    DAY_3("3 Days", 3, 2),
    WEEK("Week", 7, 3),
    MONTH("Month", 0, 4)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ScheduleScreen(
    modifier: Modifier = Modifier,
    viewModel: ScheduleViewModel = hiltViewModel(),
    onCourseClick: (String) -> Unit = {}
) {
    var gridBounds by remember { mutableStateOf<Rect?>(null) }

    val activeSemester by viewModel.activeSemester.collectAsStateWithLifecycle()
    val courses by viewModel.courses.collectAsStateWithLifecycle()
    val classes by viewModel.classes.collectAsStateWithLifecycle()
    val attendance by viewModel.attendance.collectAsStateWithLifecycle()
    val tasks by viewModel.tasks.collectAsStateWithLifecycle()
    val exams by viewModel.exams.collectAsStateWithLifecycle()
    val holidays by viewModel.holidays.collectAsStateWithLifecycle()
    val showTasksOnTimetable by viewModel.showTasksOnTimetable.collectAsStateWithLifecycle()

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
    val combinedLiquidBackdrop = remember(combinedBackdrop) { combinedBackdrop.toLiquidGlassBackdrop() }

    val hourHeight = if (currentViewMode == ScheduleViewMode.DAY_1) 66.dp else 50.dp
    val startHour = 0
    val totalHours = 24

    val verticalScrollState = rememberScrollState()
    var selectedClassForMenu by remember { mutableStateOf<Pair<ClassSession, String>?>(null) }
    var selectedBlockBounds by remember { mutableStateOf<Rect?>(null) }
    var selectedBlockShowAnchorSeed by remember { mutableStateOf(false) }
    var activeBlockKey by remember { mutableStateOf<String?>(null) }
    var isAttendanceOriginHidden by remember { mutableStateOf(false) }
    var showAttendanceMenu by remember { mutableStateOf(false) }
    var selectedClassForShift by remember { mutableStateOf<Pair<ClassSession, LocalDate>?>(null) }
    var showShiftModal by remember { mutableStateOf(false) }
    var selectedTaskForMenu by remember { mutableStateOf<Task?>(null) }
    var selectedTaskBounds by remember { mutableStateOf<Rect?>(null) }
    var showTaskMenu by remember { mutableStateOf(false) }
    var taskToEdit by remember { mutableStateOf<Task?>(null) }
    var showEditTaskDialog by remember { mutableStateOf(false) }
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
        val scrollPx = with(density) {
            ((earliestHour.toFloat() * hourHeight.toPx()) - 10.dp.toPx()).toInt().coerceAtLeast(0)
        }
        verticalScrollState.scrollTo(scrollPx)
    }

    var lastScaledHourHeight by remember { mutableStateOf(hourHeight) }
    LaunchedEffect(hourHeight) {
        if (lastScaledHourHeight != hourHeight && verticalScrollState.value > 0) {
            val ratio = hourHeight.value / lastScaledHourHeight.value
            verticalScrollState.scrollTo((verticalScrollState.value * ratio).toInt())
        }
        lastScaledHourHeight = hourHeight
    }

    Box(modifier = Modifier.fillMaxSize()) {
        val layoutSpec = LocalClassFlowLayoutSpec.current
        val statusBarHeight = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val isDark = ThemeState.isDark

        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(top = statusBarHeight + 64.dp)
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .layerBackdrop(weekContentBackdrop)
            ) {
                val totalWidth = maxWidth
                val timelineWidth = layoutSpec.timeAxisWidth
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
                            // Top Header Spacer (Matches Day Strip Height + optional untimed tasks row)
                            Spacer(modifier = Modifier.height(58.dp))
                            if (untimedRowHeight > 0.dp) {
                                Spacer(modifier = Modifier.height(untimedRowHeight))
                            }
                            Spacer(modifier = Modifier.height(0.5.dp))

                            // Time Labels synchronized cleanly with grid scroll without nested scrollables.
                            // wrapContentHeight(unbounded = true) ensures all 24 hours measure and render
                            // instead of getting truncated to the viewport height below ~15:00.
                            val axisLabelColor = if (isDark) {
                                Color.White.copy(alpha = 0.56f)
                            } else {
                                Color(0xFF3C3C43).copy(alpha = 0.72f)
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .clipToBounds(),
                                contentAlignment = Alignment.TopStart
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .wrapContentHeight(align = Alignment.Top, unbounded = true)
                                        .graphicsLayer {
                                            translationY = -verticalScrollState.value.toFloat()
                                        }
                                        .padding(end = 6.dp),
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
                                                style = TextStyle(
                                                    fontFamily = InterFontFamily,
                                                    fontSize = 10.sp,
                                                    lineHeight = 12.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    color = axisLabelColor,
                                                    fontFeatureSettings = "tnum"
                                                ),
                                                maxLines = 1,
                                                softWrap = false,
                                                modifier = Modifier.offset(y = if (hour == startHour) 1.dp else (-6).dp)
                                            )
                                        }
                                    }
                                    // Bottom padding spacer so numbers scroll cleanly above bottom bar
                                    Spacer(modifier = Modifier.height(108.dp))
                                }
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
                                    MonthCalendarGrid(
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
                                        onClassClick = { session, dateStr, bounds ->
                                            selectedClassForMenu = session to dateStr
                                            selectedBlockBounds = bounds
                                            selectedBlockShowAnchorSeed = false
                                            activeBlockKey = null
                                            isAttendanceOriginHidden = false
                                            showAttendanceMenu = true
                                        },
                                        onTaskClick = { task, bounds ->
                                            selectedTaskForMenu = task
                                            selectedTaskBounds = bounds
                                            showTaskMenu = true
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
                                    ScheduleTimedGridPage(
                                        page = page,
                                        viewMode = viewMode,
                                        baseMonday = baseMonday,
                                        baseDate = baseDate,
                                        threeDayBaseDate = threeDayBaseDate,
                                        contentWidth = contentWidth,
                                        totalWidth = totalWidth,
                                        hourHeight = hourHeight,
                                        startHour = startHour,
                                        totalHours = totalHours,
                                        untimedRowHeight = untimedRowHeight,
                                        verticalScrollState = verticalScrollState,
                                        isDark = isDark,
                                        activeSemester = activeSemester,
                                        courses = courses,
                                        classes = classes,
                                        attendance = attendance,
                                        holidays = holidays,
                                        tasks = tasks,
                                        exams = exams,
                                        showTasksOnTimetable = showTasksOnTimetable,
                                        activeBlockKey = activeBlockKey,
                                        isAttendanceOriginHidden = isAttendanceOriginHidden,
                                        onDayHeaderClick = { date ->
                                            focusedDate = date
                                            val targetDayPage = 5000 + ChronoUnit.DAYS.between(baseDate, date).toInt()
                                            coroutineScope.launch {
                                                dayPagerState.scrollToPage(targetDayPage)
                                            }
                                            currentViewMode = ScheduleViewMode.DAY_1
                                        },
                                        onClassClick = { session, dateStr, bounds, blockKey ->
                                            selectedClassForMenu = session to dateStr
                                            selectedBlockBounds = bounds
                                            selectedBlockShowAnchorSeed = false
                                            activeBlockKey = blockKey
                                            isAttendanceOriginHidden = false
                                            showAttendanceMenu = true
                                        },
                                        onExamClick = { exam ->
                                            selectedExamForDetail = exam
                                        },
                                        onTaskClick = { task, bounds ->
                                            selectedTaskForMenu = task
                                            selectedTaskBounds = bounds
                                            showTaskMenu = true
                                        }
                                    )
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

        val menuSurfaceTint = glassFallbackSurfaceColor(!isDark)

        LiquidHeader(
            title = headerTitle,
            titleFontSize = if (isNotCurrentPeriod) 25.sp else null,
            backdrop = combinedBackdrop,
            actions = {
                if (isNotCurrentPeriod) {
                    LiquidHeaderTextPillButton(
                        text = "Today",
                        liquidBackdrop = combinedLiquidBackdrop,
                        height = 40.dp,
                        horizontalPadding = 13.dp,
                        onClick = {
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
                    )
                }

                // View Mode Selector Pill — native glass Floating Chrome Liquid Glass `[📅 Week ⌄]`
                val viewPillMotion = rememberLiquidGlassButtonMotion(
                    pressLift = 3.5.dp,
                    maxTravel = 11.dp,
                    dragResponse = 0.26f,
                    stretchAmount = 0.08f,
                    glowIntensity = 0.20f,
                )
                Box(
                    modifier = Modifier
                        .height(40.dp)
                        .liquidMenuAnchor { bounds ->
                            if (bounds != Rect.Zero) viewMenuAnchorBounds = bounds
                        }
                        .drawLiquidGlass(
                            backdrop = combinedLiquidBackdrop,
                            shape = { LiquidCapsule() },
                            specular = if (LiquidGlass.supportsRefraction) null else {
                                { glassFallbackSpecular(!isDark) }
                            },
                            depthShadow = { floatingChromeDepthShadow(!isDark) },
                            layerBlock = {
                                with(viewPillMotion) { applyTransform() }
                                alpha = if (isViewMenuEffectActive) 0f else 1f
                            },
                            effects = {
                                applyFloatingChromeGlass(
                                    density = density,
                                    isLightTheme = !isDark,
                                )
                            },
                            onDrawSurface = if (LiquidGlass.supportsRefraction) null else {
                                { drawRect(menuSurfaceTint) }
                            }
                        )
                        .then(
                            if (!isViewMenuEffectActive) {
                                Modifier.liquidGlassButtonHighlight(viewPillMotion) { CircleShape }
                            } else Modifier
                        )
                        .liquidGlassButtonInput(
                            motion = viewPillMotion,
                            enabled = !isViewMenuEffectActive,
                            consumesDrag = true,
                            contentDescription = "Switch View Mode",
                            onClick = {
                                showViewModeMenu = true
                            }
                        )
                        .padding(horizontal = 11.dp),
                    contentAlignment = Alignment.Center
                ) {
                    WeekViewModePillContent(
                        icon = currentViewIcon,
                        isDark = isDark
                    )
                }
            }
        )

        // View Mode Morphing Liquid Glass Menu (morphs directly out of `[📅 Week ⌄]`)
        viewMenuAnchorBounds?.let { anchor ->
            val menuAccent = if (isDark) Color(0xFF0A84FF) else Color(0xFF007AFF)
            val menuBorderTint = if (isDark) Color.White.copy(alpha = 0.24f) else Color.Black.copy(alpha = 0.08f)
            val menuItemStyle = remember {
                androidx.compose.ui.text.TextStyle(fontSize = 15.5.sp, fontFamily = InterFontFamily)
            }
            val modeOptions = remember {
                listOf(
                    Triple(ScheduleViewMode.DAY_1, "1 Day", Icons.Default.CalendarToday),
                    Triple(ScheduleViewMode.DAY_3, "3 Days", AppIcons.Columns),
                    Triple(ScheduleViewMode.WEEK, "Week", AppIcons.Calendar),
                    Triple(ScheduleViewMode.MONTH, "Month", Icons.Default.CalendarMonth)
                )
            }
            LiquidGlassMenu(
                expanded = showViewModeMenu,
                onDismissRequest = { showViewModeMenu = false },
                anchorBounds = anchor,
                backdrop = combinedLiquidBackdrop,
                width = 182.dp,
                cornerRadius = 28.dp,
                anchorCornerRadius = 20.dp,
                anchorSurfaceColor = menuSurfaceTint,
                anchorBorderColor = menuBorderTint,
                anchorContent = {
                    WeekViewModePillContent(
                        icon = currentViewIcon,
                        isDark = isDark
                    )
                },
                onOriginVisibilityChanged = { hidden ->
                    isViewMenuEffectActive = hidden
                },
                onCollapseFinished = {
                    isViewMenuEffectActive = false
                }
            ) {
                modeOptions.forEachIndexed { idx, (selectedMode, label, modeIcon) ->
                    val isSelected = (selectedMode == currentViewMode)
                    LiquidGlassMenuItem(
                        text = label,
                        selected = isSelected,
                        textStyle = menuItemStyle,
                        selectedColor = menuAccent,
                        modifier = Modifier.liquidMenuItemReveal(idx),
                        leadingIcon = {
                            Icon(
                                imageVector = modeIcon,
                                contentDescription = null,
                                tint = if (isSelected) menuAccent else if (isDark) Color.White.copy(alpha = 0.88f) else Color(0xFF1C1C1E),
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        onClick = {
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
                        }
                    )
                }
            }
        }


        ScheduleDialogsHost(
            viewModel = viewModel,
            combinedBackdrop = combinedBackdrop,
            combinedLiquidBackdrop = combinedLiquidBackdrop,
            courses = courses,
            classes = classes,
            attendance = attendance,
            holidays = holidays,
            selectedClassForMenu = selectedClassForMenu,
            selectedBlockBounds = selectedBlockBounds,
            selectedBlockShowAnchorSeed = selectedBlockShowAnchorSeed,
            activeBlockKey = activeBlockKey,
            showAttendanceMenu = showAttendanceMenu,
            onAttendanceMenuDismiss = { showAttendanceMenu = false },
            onOriginVisibilityChanged = { hidden -> isAttendanceOriginHidden = hidden },
            onAttendanceDismissFinished = {
                isAttendanceOriginHidden = false
                activeBlockKey = null
                selectedClassForMenu = null
                selectedBlockBounds = null
            },
            onRequestDeleteClass = { pendingDeleteClass = it },
            selectedClassForShift = selectedClassForShift,
            showShiftModal = showShiftModal,
            onRequestShift = { session, date ->
                selectedClassForShift = session to date
                showShiftModal = true
            },
            onShiftModalDismiss = { showShiftModal = false },
            selectedExamForDetail = selectedExamForDetail,
            onExamDetailDismiss = { selectedExamForDetail = null },
            onRequestDeleteExam = { pendingDeleteExam = it },
            selectedTaskForMenu = selectedTaskForMenu,
            selectedTaskBounds = selectedTaskBounds,
            showTaskMenu = showTaskMenu,
            onTaskMenuDismiss = { showTaskMenu = false },
            onTaskMenuDismissFinished = {
                selectedTaskForMenu = null
                selectedTaskBounds = null
            },
            onRequestEditTask = { task ->
                taskToEdit = task
                showEditTaskDialog = true
            },
            onRequestDeleteTask = { pendingDeleteTask = it },
            taskToEdit = taskToEdit,
            showEditTaskDialog = showEditTaskDialog,
            onEditTaskDismiss = {
                showEditTaskDialog = false
                taskToEdit = null
            },
            holidayToEdit = holidayToEdit,
            showHolidayDialog = showHolidayDialog,
            onHolidayDialogDismiss = {
                showHolidayDialog = false
                holidayToEdit = null
            },
            pendingDeleteClass = pendingDeleteClass,
            onPendingDeleteClassChange = { pendingDeleteClass = it },
            pendingDeleteExam = pendingDeleteExam,
            onPendingDeleteExamChange = { pendingDeleteExam = it },
            pendingDeleteTask = pendingDeleteTask,
            onPendingDeleteTaskChange = { pendingDeleteTask = it },
            pendingDeleteHoliday = pendingDeleteHoliday,
            onPendingDeleteHolidayChange = { pendingDeleteHoliday = it },
            onCourseClick = onCourseClick
        )
    }
}

internal sealed interface WeekGridItem {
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
