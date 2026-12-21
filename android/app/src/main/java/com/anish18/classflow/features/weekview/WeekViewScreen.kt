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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
import com.anish18.classflow.core.designsystem.glass.agsl.LiquidGlass
import com.anish18.classflow.core.designsystem.glass.agsl.components.LiquidGlassMenu
import com.anish18.classflow.core.designsystem.glass.agsl.components.LiquidGlassMenuItem
import com.anish18.classflow.core.designsystem.glass.agsl.components.liquidMenuAnchor
import com.anish18.classflow.core.designsystem.glass.agsl.components.liquidMenuItemReveal
import com.anish18.classflow.core.designsystem.glass.agsl.drawLiquidGlass
import com.anish18.classflow.core.designsystem.glass.agsl.effects.applyIos27FloatingChromeGlass
import com.anish18.classflow.core.designsystem.glass.agsl.effects.ios27FallbackSpecular
import com.anish18.classflow.core.designsystem.glass.agsl.effects.ios27FallbackSurfaceColor
import com.anish18.classflow.core.designsystem.glass.agsl.effects.ios27FloatingChromeDepthShadow
import com.anish18.classflow.core.designsystem.glass.agsl.shapes.LiquidCapsule
import com.anish18.classflow.core.designsystem.icons.AppIcons
import com.anish18.classflow.core.designsystem.theme.*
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
import com.anish18.classflow.core.designsystem.glass.engine.backdrops.layerBackdrop
import com.anish18.classflow.core.designsystem.glass.engine.backdrops.rememberCombinedBackdrop
import com.anish18.classflow.core.designsystem.glass.engine.backdrops.rememberLayerBackdrop
import com.anish18.classflow.core.designsystem.glass.engine.drawBackdrop
import com.anish18.classflow.core.designsystem.glass.engine.effects.blur
import com.anish18.classflow.core.designsystem.glass.engine.effects.lens
import com.anish18.classflow.core.designsystem.glass.engine.effects.vibrancy
import com.anish18.classflow.core.designsystem.glass.engine.highlight.Highlight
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
                val timelineWidth = 44.dp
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
                                        onClassClick = { session, dateStr, bounds ->
                                            selectedClassForMenu = session to dateStr
                                            selectedBlockBounds = bounds
                                            selectedBlockShowAnchorSeed = false
                                            activeBlockKey = null
                                            isAttendanceOriginHidden = false
                                            showAttendanceMenu = true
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
                                        .height(0.5.dp)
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
                                    // Crisp horizontal hourly divider lines
                                    val hLineColor = if (isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.08f)
                                    (0..totalHours).forEach { i ->
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .offset(y = hourHeight * i)
                                                .height(0.5.dp)
                                                .background(hLineColor)
                                        )
                                    }

                                    // Subtle vertical day divider lines
                                    val vLineColor = if (isDark) Color.White.copy(alpha = 0.07f) else Color.Black.copy(alpha = 0.06f)
                                    (0..numDays).forEach { i ->
                                        Box(
                                            modifier = Modifier
                                                .offset(x = columnWidth * i)
                                                .height(hourHeight * totalHours)
                                                .width(0.5.dp)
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
                                                    val due = task.dueTime ?: return@forEach
                                                    val sMin = timeToMinutes(due)
                                                    if (sMin >= 0) {
                                                        add(WeekGridItem.TaskItem(task, "task_${task.id}", sMin, sMin + 30))
                                                    }
                                                }
                                            }
                                        }

                                        val placedItems = remember(dayGridItems) { layoutWeekDayItems(dayGridItems) }
                                        val isAcademicHolidayDay = holidays.any { it.date == dateStr && it.isAcademic }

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
                                                    val attendanceStatus = attendanceRecord?.status?.lowercase()
                                                    val isPresent = attendanceStatus == "present" || attendanceStatus == "attended"
                                                    val isAbsent = attendanceStatus == "absent"
                                                    val isCancelled = attendanceStatus == "cancelled"
                                                    val isShiftedAway = attendanceStatus == "shifted"
                                                    val isShiftedIn = shiftedInRecord != null
                                                    val isSuspended = isAcademicHolidayDay || isCancelled || isShiftedAway
                                                    val blockTint = if (isShiftedIn || isShiftedAway) NeonPurple else courseColor
                                                    val blockStyle = weekBlockStyle(
                                                        baseColor = blockTint,
                                                        isDark = isDark,
                                                        isSuspended = isSuspended,
                                                        isEmphasizedBorder = isShiftedIn || isShiftedAway
                                                    )
                                                    val rimBorderColor = when {
                                                        isShiftedIn || isShiftedAway -> blockStyle.border
                                                        isCancelled || isAcademicHolidayDay -> NeonOrange.copy(alpha = if (isDark) 0.42f else 0.36f)
                                                        else -> blockStyle.border
                                                    }
                                                    val rimBorderWidth = if (isShiftedIn || isShiftedAway) 1.dp else 0.65.dp
                                                    val statusBadge: Pair<ImageVector, Color>? = when {
                                                        isAcademicHolidayDay -> Icons.Default.WbSunny to NeonGreen
                                                        isPresent -> Icons.Default.CheckCircle to Color(0xFF34C759)
                                                        isAbsent -> Icons.Default.Cancel to Color(0xFFFF453A)
                                                        isCancelled -> Icons.Default.DoNotDisturbOn to Color(0xFFFF9F0A)
                                                        isShiftedIn || isShiftedAway -> Icons.Default.EventRepeat to NeonPurple
                                                        else -> null
                                                    }

                                                    val blockKey = "${session.id}_${dateStr}_${session.startTime}"
                                                    var blockBounds by remember(blockKey) { mutableStateOf<Rect?>(null) }
                                                    var badgeBounds by remember(blockKey) { mutableStateOf<Rect?>(null) }
                                                    val blockShape = RoundedCornerShape(cornerRadius)
                                                    val isExpandedSingleDay = numDays == 1 && placed.laneCount == 1
                                                    val isOriginBadgeHidden = isExpandedSingleDay && isAttendanceOriginHidden && activeBlockKey == blockKey

                                                    Box(
                                                        modifier = Modifier
                                                            .offset(x = leftOffset, y = cardY)
                                                            .width(colWidth)
                                                            .height(cardHeight)
                                                            .onGloballyPositioned { coords ->
                                                                val b = coords.boundsInWindow()
                                                                if (b != Rect.Zero) blockBounds = b
                                                            }
                                                            .clip(blockShape)
                                                            .background(blockStyle.fill)
                                                            .border(rimBorderWidth, rimBorderColor, blockShape)
                                                            .clickable {
                                                                selectedClassForMenu = session to dateStr
                                                                val useBadgeSeed = isExpandedSingleDay && badgeBounds != null
                                                                selectedBlockBounds = if (useBadgeSeed) badgeBounds else blockBounds
                                                                selectedBlockShowAnchorSeed = false
                                                                activeBlockKey = blockKey
                                                                isAttendanceOriginHidden = false
                                                                showAttendanceMenu = true
                                                            }
                                                    ) {
                                                        Box(
                                                            modifier = Modifier
                                                                .align(Alignment.CenterStart)
                                                                .width(if (isCompactBlock) 3.dp else 3.5.dp)
                                                                .fillMaxHeight()
                                                                .background(blockStyle.stripe)
                                                        )
                                                        val titleColor = if (isExpandedSingleDay) {
                                                            blockStyle.expandedTitle
                                                        } else {
                                                            blockStyle.title
                                                        }
                                                        val subtitleColor = blockStyle.subtitle
                                                        val classRoom = session.room?.takeIf { it.isNotBlank() }
                                                            ?: associatedCourse?.room?.takeIf { it.isNotBlank() }

                                                        if (isExpandedSingleDay) {
                                                            val metaText = buildString {
                                                                append("${session.startTime.take(5)} – ${session.endTime.take(5)}")
                                                                if (!classRoom.isNullOrBlank()) append("  •  $classRoom")
                                                            }
                                                            val expandedPillLabel = when {
                                                                isAcademicHolidayDay -> "HOLIDAY"
                                                                isPresent -> "PRESENT"
                                                                isAbsent -> "ABSENT"
                                                                isCancelled -> "CANCELLED"
                                                                isShiftedIn || isShiftedAway -> "SHIFTED"
                                                                else -> "MARK"
                                                            }
                                                            val expandedPillBg = when {
                                                                isPresent -> Color(0xFF34C759).copy(alpha = 0.22f)
                                                                isAbsent -> Color(0xFFFF453A).copy(alpha = 0.22f)
                                                                isCancelled -> Color(0xFFFF9F0A).copy(alpha = 0.20f)
                                                                isShiftedIn || isShiftedAway -> NeonPurple.copy(alpha = 0.22f)
                                                                else -> if (isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.08f)
                                                            }
                                                            val expandedPillTextCol = when {
                                                                isPresent -> Color(0xFF34C759)
                                                                isAbsent -> Color(0xFFFF453A)
                                                                isCancelled -> Color(0xFFFF9F0A)
                                                                isShiftedIn || isShiftedAway -> NeonPurple
                                                                else -> if (isDark) Color.White.copy(alpha = 0.88f) else Color(0xFF1C1C1E)
                                                            }

                                                            Row(
                                                                modifier = Modifier
                                                                    .fillMaxSize()
                                                                    .padding(start = 13.dp, end = 11.dp, top = 5.dp, bottom = 5.dp),
                                                                verticalAlignment = Alignment.CenterVertically,
                                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                                            ) {
                                                                Column(
                                                                    modifier = Modifier.weight(1f),
                                                                    verticalArrangement = Arrangement.Center
                                                                ) {
                                                                    Text(
                                                                        text = associatedCourse?.name?.takeIf { it.isNotBlank() }
                                                                            ?: associatedCourse?.shortName ?: "Class",
                                                                        color = titleColor,
                                                                        fontSize = 13.5.sp,
                                                                        lineHeight = 15.5.sp,
                                                                        fontWeight = FontWeight.SemiBold,
                                                                        maxLines = 1,
                                                                        overflow = TextOverflow.Ellipsis
                                                                    )
                                                                    if (cardHeight >= 36.dp) {
                                                                        Spacer(Modifier.height(2.dp))
                                                                        Text(
                                                                            text = metaText,
                                                                            color = subtitleColor,
                                                                            fontSize = 11.sp,
                                                                            lineHeight = 13.sp,
                                                                            fontWeight = FontWeight.Medium,
                                                                            maxLines = 1,
                                                                            overflow = TextOverflow.Ellipsis
                                                                        )
                                                                    }
                                                                }

                                                                Row(
                                                                    modifier = Modifier
                                                                        .onGloballyPositioned { coords ->
                                                                            val b = coords.boundsInWindow()
                                                                            if (b != Rect.Zero) badgeBounds = b
                                                                        }
                                                                        .graphicsLayer {
                                                                            alpha = if (isOriginBadgeHidden) 0f else 1f
                                                                        }
                                                                        .clip(CircleShape)
                                                                        .background(expandedPillBg)
                                                                        .padding(horizontal = 9.dp, vertical = 4.dp),
                                                                    verticalAlignment = Alignment.CenterVertically,
                                                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                                ) {
                                                                    statusBadge?.let { (badgeIcon, badgeColor) ->
                                                                        Icon(
                                                                            imageVector = badgeIcon,
                                                                            contentDescription = null,
                                                                            tint = badgeColor,
                                                                            modifier = Modifier.size(12.dp)
                                                                        )
                                                                    }
                                                                    Text(
                                                                        text = expandedPillLabel,
                                                                        color = expandedPillTextCol,
                                                                        fontSize = 10.sp,
                                                                        lineHeight = 12.sp,
                                                                        fontWeight = FontWeight.Bold,
                                                                        letterSpacing = 0.25.sp,
                                                                        maxLines = 1
                                                                    )
                                                                    if (expandedPillLabel == "MARK") {
                                                                        Icon(
                                                                            imageVector = Icons.Default.KeyboardArrowDown,
                                                                            contentDescription = null,
                                                                            tint = expandedPillTextCol.copy(alpha = 0.85f),
                                                                            modifier = Modifier.size(12.dp)
                                                                        )
                                                                    }
                                                                }
                                                            }
                                                        } else {
                                                            Column(
                                                                modifier = Modifier
                                                                    .fillMaxSize()
                                                                    .padding(
                                                                        start = if (isCompactBlock) 6.dp else 9.dp,
                                                                        end = if (isCompactBlock) 3.dp else 6.dp,
                                                                        top = if (isCompactBlock) 4.dp else 5.5.dp,
                                                                        bottom = if (isCompactBlock) 3.5.dp else 5.dp
                                                                    ),
                                                                verticalArrangement = Arrangement.spacedBy(if (isCompactBlock) 1.5.dp else 2.dp)
                                                            ) {
                                                                val titleText = associatedCourse?.shortName?.takeIf { it.isNotBlank() } ?: "CLASS"
                                                                if (isCompactBlock) {
                                                                    Text(
                                                                        text = titleText,
                                                                        color = titleColor,
                                                                        fontSize = 10.sp,
                                                                        lineHeight = 11.5.sp,
                                                                        fontWeight = FontWeight.Bold,
                                                                        maxLines = 1,
                                                                        overflow = TextOverflow.Ellipsis
                                                                    )
                                                                    if ((!classRoom.isNullOrBlank() && cardHeight >= 30.dp) || statusBadge != null) {
                                                                        Row(
                                                                            modifier = Modifier.fillMaxWidth(),
                                                                            horizontalArrangement = Arrangement.SpaceBetween,
                                                                            verticalAlignment = Alignment.CenterVertically
                                                                        ) {
                                                                            if (!classRoom.isNullOrBlank() && cardHeight >= 30.dp) {
                                                                                Text(
                                                                                    text = classRoom,
                                                                                    color = subtitleColor,
                                                                                    fontSize = 8.5.sp,
                                                                                    fontWeight = FontWeight.Medium,
                                                                                    maxLines = 1,
                                                                                    overflow = TextOverflow.Ellipsis,
                                                                                    modifier = Modifier.weight(1f)
                                                                                )
                                                                            } else {
                                                                                Spacer(modifier = Modifier.weight(1f))
                                                                            }
                                                                            statusBadge?.let { (badgeIcon, badgeColor) ->
                                                                                Icon(
                                                                                    imageVector = badgeIcon,
                                                                                    contentDescription = null,
                                                                                    tint = badgeColor,
                                                                                    modifier = Modifier
                                                                                        .padding(start = 2.dp)
                                                                                        .size(10.dp)
                                                                                )
                                                                            }
                                                                        }
                                                                    }
                                                                } else {
                                                                    Row(
                                                                        modifier = Modifier.fillMaxWidth(),
                                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                                        verticalAlignment = Alignment.CenterVertically
                                                                    ) {
                                                                        Text(
                                                                            text = titleText,
                                                                            color = titleColor,
                                                                            fontSize = 11.sp,
                                                                            lineHeight = 13.sp,
                                                                            fontWeight = FontWeight.Bold,
                                                                            maxLines = 1,
                                                                            overflow = TextOverflow.Ellipsis,
                                                                            modifier = Modifier.weight(1f)
                                                                        )
                                                                        statusBadge?.let { (badgeIcon, badgeColor) ->
                                                                            Icon(
                                                                                imageVector = badgeIcon,
                                                                                contentDescription = null,
                                                                                tint = badgeColor,
                                                                                modifier = Modifier
                                                                                    .padding(start = 2.dp)
                                                                                    .size(12.dp)
                                                                            )
                                                                        }
                                                                    }
                                                                    if (cardHeight >= 36.dp) {
                                                                        val meta = buildString {
                                                                            append("${session.startTime.take(5)}–${session.endTime.take(5)}")
                                                                            if (!classRoom.isNullOrBlank()) append(" • $classRoom")
                                                                        }
                                                                        Text(
                                                                            text = meta,
                                                                            color = subtitleColor,
                                                                            fontSize = 9.5.sp,
                                                                            fontWeight = FontWeight.SemiBold,
                                                                            maxLines = 1,
                                                                            overflow = TextOverflow.Ellipsis
                                                                        )
                                                                    } else if (!classRoom.isNullOrBlank() && cardHeight >= 30.dp) {
                                                                        Text(
                                                                            text = classRoom,
                                                                            color = subtitleColor,
                                                                            fontSize = 8.5.sp,
                                                                            fontWeight = FontWeight.Medium,
                                                                            maxLines = 1,
                                                                            overflow = TextOverflow.Ellipsis
                                                                        )
                                                                    }
                                                                }
                                                            }
                                                        }
                                                    }
                                                }

                                                is WeekGridItem.ExamItem -> {
                                                    val exam = gridItem.exam
                                                    val examCourse = courses.find { it.id == exam.courseId }
                                                    val examAccent = if (exam.isCompleted) NeonGreen else NeonPink
                                                    val examStyle = weekBlockStyle(
                                                        baseColor = examAccent,
                                                        isDark = isDark,
                                                        isSuspended = exam.isCompleted
                                                    )
                                                    val examShape = RoundedCornerShape(cornerRadius)
                                                    Box(
                                                        modifier = Modifier
                                                            .offset(x = leftOffset, y = cardY)
                                                            .width(colWidth)
                                                            .height(cardHeight)
                                                            .clip(examShape)
                                                            .background(examStyle.fill)
                                                            .border(0.65.dp, examStyle.border, examShape)
                                                            .clickable { selectedExamForDetail = exam }
                                                    ) {
                                                        Box(
                                                            modifier = Modifier
                                                                .align(Alignment.CenterStart)
                                                                .width(if (isCompactBlock) 3.dp else 3.5.dp)
                                                                .fillMaxHeight()
                                                                .background(examStyle.stripe)
                                                        )
                                                        Column(
                                                            modifier = Modifier
                                                                .fillMaxSize()
                                                                .padding(
                                                                    start = if (isCompactBlock) 6.dp else 9.dp,
                                                                    end = if (isCompactBlock) 3.dp else 8.dp,
                                                                    top = if (isCompactBlock) 4.dp else 6.dp,
                                                                    bottom = if (isCompactBlock) 3.5.dp else 6.dp
                                                                ),
                                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                                        ) {
                                                            Text(
                                                                text = if (isCompactBlock) (examCourse?.shortName ?: "EXAM") else "${examCourse?.shortName?.let { "$it: " } ?: ""}${exam.title}",
                                                                color = if (isCompactBlock) examStyle.title else examStyle.expandedTitle,
                                                                fontSize = if (isCompactBlock) 9.5.sp else 12.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                textDecoration = if (exam.isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                                                                maxLines = if (isCompactBlock) 1 else 2,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                            if (isCompactBlock && cardHeight >= 30.dp) {
                                                                Text(
                                                                    text = exam.title,
                                                                    color = examStyle.subtitle,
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
                                                    val taskStyle = weekBlockStyle(
                                                        baseColor = taskColor,
                                                        isDark = isDark,
                                                        isSuspended = isDone
                                                    )
                                                    val taskShape = RoundedCornerShape(cornerRadius)
                                                    Box(
                                                        modifier = Modifier
                                                            .offset(x = leftOffset, y = cardY)
                                                            .width(colWidth)
                                                            .height(cardHeight)
                                                            .clip(taskShape)
                                                            .background(taskStyle.fill)
                                                            .border(0.65.dp, taskStyle.border, taskShape)
                                                            .clickable { selectedTaskForDetail = task }
                                                    ) {
                                                        Box(
                                                            modifier = Modifier
                                                                .align(Alignment.CenterStart)
                                                                .width(if (isCompactBlock) 3.dp else 3.5.dp)
                                                                .fillMaxHeight()
                                                                .background(taskStyle.stripe)
                                                        )
                                                        Column(
                                                            modifier = Modifier
                                                                .fillMaxSize()
                                                                .padding(
                                                                    start = if (isCompactBlock) 6.dp else 9.dp,
                                                                    end = if (isCompactBlock) 3.dp else 6.dp,
                                                                    top = if (isCompactBlock) 3.5.dp else 5.5.dp,
                                                                    bottom = if (isCompactBlock) 3.5.dp else 5.dp
                                                                ),
                                                            verticalArrangement = Arrangement.spacedBy(1.5.dp)
                                                        ) {
                                                            Text(
                                                                text = if (isCompactBlock) (taskCourse?.shortName ?: "TASK") else task.title,
                                                                color = if (isCompactBlock) taskStyle.title else taskStyle.expandedTitle,
                                                                fontSize = if (isCompactBlock) 9.5.sp else 11.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                textDecoration = if (isDone) TextDecoration.LineThrough else TextDecoration.None,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                            if (isCompactBlock && cardHeight >= 28.dp) {
                                                                Text(
                                                                    text = task.title,
                                                                    color = taskStyle.subtitle,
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

        val menuSurfaceTint = ios27FallbackSurfaceColor(!isDark)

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

                // View Mode Selector Pill — iOS 26/27 Floating Chrome Liquid Glass `[📅 Week ⌄]`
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
                                { ios27FallbackSpecular(!isDark) }
                            },
                            depthShadow = { ios27FloatingChromeDepthShadow(!isDark) },
                            layerBlock = {
                                with(viewPillMotion) { applyTransform() }
                                alpha = if (isViewMenuEffectActive) 0f else 1f
                            },
                            effects = {
                                applyIos27FloatingChromeGlass(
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
                                viewPillMotion.highlightModifier { CircleShape }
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

        CompositionLocalProvider(
            LocalBackdrop provides combinedBackdrop,
            LocalLiquidGlassBackdrop provides combinedLiquidBackdrop
        ) {
        // ---------------------------------------------------------------------------
        // iOS Morphing Attendance Context Menu + Shift Class Sheet
        // ---------------------------------------------------------------------------
        val menuPair = selectedClassForMenu
        val menuSession = menuPair?.first
        val menuDateStr = menuPair?.second ?: LocalDate.now().toString()
        val menuDate = remember(menuDateStr) {
            try { LocalDate.parse(menuDateStr) } catch (_: Exception) { LocalDate.now() }
        }
        val menuAttendanceRecord = remember(attendance, menuSession?.id, menuDateStr) {
            if (menuSession != null) attendance.find { it.classId == menuSession.id && it.date == menuDateStr } else null
        }
        val menuShiftedInRecord = remember(attendance, menuSession?.id, menuDateStr) {
            if (menuSession != null) attendance.find { it.classId == menuSession.id && it.shiftedToDate == menuDateStr && it.status == "shifted" } else null
        }
        val menuCourse = remember(courses, menuSession?.courseId) {
            courses.find { it.id == menuSession?.courseId }
        }
        val menuSessionTime = menuSession?.let { "${it.startTime.take(5)}–${it.endTime.take(5)}" } ?: ""

        androidx.compose.runtime.key(activeBlockKey) {
            AttendanceDialog(
                currentStatus = menuAttendanceRecord?.status,
                isFuture = menuDate.isAfter(LocalDate.now()),
                visible = showAttendanceMenu && menuSession != null,
                anchorBounds = selectedBlockBounds,
                courseName = menuCourse?.shortName?.ifBlank { menuCourse.name } ?: menuCourse?.name,
                courseColorHex = menuCourse?.color,
                sessionTime = menuSessionTime,
                sessionRoom = menuSession?.room,
                isExtraClass = menuSession != null && (menuSession.isExtra || menuSession.repeatMode == "once"),
                isShiftedIn = menuShiftedInRecord != null,
                showAnchorContent = selectedBlockShowAnchorSeed,
                onDeleteExtraClass = {
                    showAttendanceMenu = false
                    if (menuSession != null) pendingDeleteClass = menuSession
                },
                backdrop = combinedBackdrop,
                modifier = Modifier.zIndex(9999f),
                onDismissRequest = {
                    showAttendanceMenu = false
                },
                onOriginVisibilityChanged = { hidden ->
                    isAttendanceOriginHidden = hidden
                },
                onDismissFinished = {
                    isAttendanceOriginHidden = false
                    activeBlockKey = null
                    selectedClassForMenu = null
                    selectedBlockBounds = null
                },
                onMarkAttendance = { status ->
                    if (menuSession != null) {
                        viewModel.markAttendance(menuSession, menuDateStr, status)
                        showAttendanceMenu = false
                    }
                },
                onClearAttendance = {
                    if (menuSession != null) {
                        viewModel.removeAttendance(menuSession.id, menuDateStr)
                        showAttendanceMenu = false
                    }
                },
                onShiftClick = {
                    if (menuSession != null) {
                        selectedClassForShift = menuSession to menuDate
                        showShiftModal = true
                        showAttendanceMenu = false
                    }
                },
                onRestoreShift = {
                    if (menuSession != null) {
                        viewModel.restoreShiftClassSession(menuSession, menuDate)
                        showAttendanceMenu = false
                    }
                },
                onCourseDetailsClick = {
                    val cId = menuSession?.courseId
                    showAttendanceMenu = false
                    if (!cId.isNullOrBlank()) {
                        onCourseClick(cId)
                    }
                }
            )
        }

        val shiftPair = selectedClassForShift
        val shiftSession = shiftPair?.first
        val shiftOriginalDate = shiftPair?.second ?: LocalDate.now()
        val shiftCourse = remember(courses, shiftSession?.courseId) {
            courses.find { it.id == shiftSession?.courseId }
        }
        val isShiftSessionAlreadyShifted = remember(attendance, shiftSession?.id, shiftOriginalDate) {
            shiftSession != null && attendance.any {
                it.classId == shiftSession.id &&
                    it.status == "shifted" &&
                    (it.date == shiftOriginalDate.toString() || it.shiftedToDate == shiftOriginalDate.toString())
            }
        }
        ShiftClassLiquidDialog(
            visible = showShiftModal && shiftSession != null,
            classSession = shiftSession,
            course = shiftCourse,
            initialDate = shiftOriginalDate,
            existingClasses = classes,
            courses = courses,
            isAlreadyShifted = isShiftSessionAlreadyShifted,
            onRestoreOriginal = {
                if (shiftSession != null) {
                    viewModel.restoreShiftClassSession(shiftSession, shiftOriginalDate)
                }
            },
            onDismissRequest = { showShiftModal = false },
            onConfirmShift = { newDate, start, end, room ->
                if (shiftSession != null) {
                    viewModel.shiftClassSession(shiftSession, shiftOriginalDate, newDate, start, end, room)
                }
            }
        )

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
        } else {
            @Suppress("DEPRECATION")
            view.rootWindowInsets?.stableInsetBottom ?: 0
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
        } else {
            @Suppress("DEPRECATION")
            view.rootWindowInsets?.stableInsetBottom ?: 0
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
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val imageFile = File(exportDir, "week_schedule.png")
        FileOutputStream(imageFile).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }

        val contentUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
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

@Composable
private fun WeekViewModePillContent(
    icon: ImageVector,
    isDark: Boolean
) {
    val contentTint = if (isDark) Color.White.copy(alpha = 0.94f) else Color(0xFF1C1C1E)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = contentTint,
            modifier = Modifier.size(16.5.dp)
        )
        Icon(
            imageVector = Icons.Default.KeyboardArrowDown,
            contentDescription = null,
            tint = if (isDark) Color.White.copy(alpha = 0.65f) else Color.Black.copy(alpha = 0.55f),
            modifier = Modifier.size(14.dp)
        )
    }
}

private data class WeekBlockStyle(
    val fill: Color,
    val border: Color,
    val stripe: Color,
    val title: Color,
    val expandedTitle: Color,
    val subtitle: Color
)

private fun weekBlockStyle(
    baseColor: Color,
    isDark: Boolean,
    isSuspended: Boolean,
    isEmphasizedBorder: Boolean = false
): WeekBlockStyle {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(baseColor.toArgb(), hsv)
    val hue = hsv[0]
    val origSat = hsv[1]
    val origVal = hsv[2]
    val isChromatic = origSat > 0.12f

    return if (isDark) {
        val accentSat = if (isChromatic) (origSat * 1.06f).coerceIn(0.52f, 0.94f) else origSat
        val accentVal = origVal.coerceAtLeast(0.92f)
        val accent = Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, accentSat, accentVal)))
        val fill = lerp(Color(0xFF101013), accent, if (isSuspended) 0.11f else 0.25f)
        val borderAlpha = when {
            isEmphasizedBorder -> 0.78f
            isSuspended -> 0.28f
            else -> 0.46f
        }
        val title = lerp(accent, Color.White, 0.36f).copy(alpha = if (isSuspended) 0.60f else 1f)
        WeekBlockStyle(
            fill = fill,
            border = accent.copy(alpha = borderAlpha),
            stripe = accent.copy(alpha = if (isSuspended) 0.48f else 0.98f),
            title = title,
            expandedTitle = Color.White.copy(alpha = if (isSuspended) 0.62f else 0.96f),
            subtitle = Color.White.copy(alpha = if (isSuspended) 0.45f else 0.78f)
        )
    } else {
        val accentSat = if (isChromatic) (origSat * 1.04f).coerceIn(0.45f, 0.92f) else origSat
        val accentVal = origVal.coerceAtMost(0.86f)
        val accent = Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, accentSat, accentVal)))
        val fill = lerp(Color.White, accent, if (isSuspended) 0.08f else 0.15f)
        val borderAlpha = when {
            isEmphasizedBorder -> 0.68f
            isSuspended -> 0.22f
            else -> 0.34f
        }
        val titleSat = if (isChromatic) origSat.coerceAtLeast(0.62f) else origSat
        val titleVal = origVal.coerceAtMost(0.46f)
        val title = Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, titleSat, titleVal)))
            .copy(alpha = if (isSuspended) 0.58f else 1f)
        WeekBlockStyle(
            fill = fill,
            border = accent.copy(alpha = borderAlpha),
            stripe = accent.copy(alpha = if (isSuspended) 0.45f else 0.95f),
            title = title,
            expandedTitle = Color(0xFF111113).copy(alpha = if (isSuspended) 0.58f else 0.95f),
            subtitle = lerp(title, Color(0xFF1C1C1E), 0.35f).copy(alpha = if (isSuspended) 0.45f else 0.78f)
        )
    }
}
