package com.anish18.classflow.features.home

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.ScrollableDefaults
import androidx.compose.foundation.gestures.rememberScrollableState
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.zIndex
import androidx.hilt.navigation.compose.hiltViewModel
import com.anish18.classflow.core.data.model.ClassSession
import com.anish18.classflow.core.data.model.Exam
import com.anish18.classflow.core.data.model.Holiday
import com.anish18.classflow.core.data.model.Task
import com.anish18.classflow.core.data.model.isActiveOnDate
import com.anish18.classflow.core.designsystem.components.AttendanceDialog
import com.anish18.classflow.core.designsystem.components.CupertinoTopAppBar
import com.anish18.classflow.core.designsystem.components.ExamActionDialog
import com.anish18.classflow.core.designsystem.components.LiquidDeleteConfirmationDialog
import com.anish18.classflow.core.designsystem.components.LiquidFlowAiOrbButton
import com.anish18.classflow.core.designsystem.components.LiquidHeaderTextPillButton
import com.anish18.classflow.core.designsystem.components.LiquidWeekSelector
import com.anish18.classflow.core.designsystem.components.LocalBackdrop
import com.anish18.classflow.core.designsystem.components.LocalLiquidGlassBackdrop
import com.anish18.classflow.core.designsystem.components.ShiftClassLiquidDialog
import com.anish18.classflow.core.designsystem.components.TaskActionDialog
import com.anish18.classflow.core.designsystem.components.toLiquidGlassBackdrop
import com.anish18.classflow.core.designsystem.layout.LocalClassFlowLayoutSpec
import com.anish18.classflow.core.designsystem.layout.responsiveMaxWidth
import com.anish18.classflow.core.designsystem.glass.agsl.LiquidGlass
import com.anish18.classflow.core.designsystem.glass.agsl.depth.LiquidDepthShadow
import com.anish18.classflow.core.designsystem.glass.agsl.drawLiquidGlass
import com.anish18.classflow.core.designsystem.glass.agsl.effects.applyIos27RegularGlass
import com.anish18.classflow.core.designsystem.glass.agsl.effects.ios27FallbackSpecular
import com.anish18.classflow.core.designsystem.glass.agsl.shapes.LiquidRoundedRectangle
import com.anish18.classflow.core.designsystem.glass.engine.Backdrop
import com.anish18.classflow.core.designsystem.glass.engine.backdrops.layerBackdrop
import com.anish18.classflow.core.designsystem.glass.engine.backdrops.rememberCombinedBackdrop
import com.anish18.classflow.core.designsystem.glass.engine.backdrops.rememberLayerBackdrop
import com.anish18.classflow.core.designsystem.theme.InterFontFamily
import com.anish18.classflow.core.designsystem.theme.NeonGreen
import com.anish18.classflow.core.designsystem.theme.TextMuted
import com.anish18.classflow.core.designsystem.theme.TextPrimary
import com.anish18.classflow.core.designsystem.theme.ThemeState
import com.anish18.classflow.features.holiday.AddHolidayLiquidDialog
import com.anish18.classflow.features.tasks.AddExamLiquidDialog
import com.anish18.classflow.features.tasks.AddTaskLiquidDialog
import com.anish18.classflow.features.tasks.ExamDetailsLiquidDialog
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class, ExperimentalAnimationApi::class)
@Composable
fun HomeScreen(
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = hiltViewModel(),
    onOpenFlowAi: () -> Unit = {},
    onCourseClick: (String) -> Unit = {}
) {
    val courses by viewModel.courses.collectAsStateWithLifecycle()
    val classes by viewModel.classes.collectAsStateWithLifecycle()
    val activeSemester by viewModel.activeSemester.collectAsStateWithLifecycle()
    val selectedDate by viewModel.selectedDate.collectAsStateWithLifecycle()
    val attendance by viewModel.attendance.collectAsStateWithLifecycle()
    val allAttachments by viewModel.allAttachments.collectAsStateWithLifecycle()
    val holidays by viewModel.holidays.collectAsStateWithLifecycle()
    val tasks by viewModel.tasks.collectAsStateWithLifecycle()
    val exams by viewModel.exams.collectAsStateWithLifecycle()
    val density = LocalDensity.current

    var selectedTaskCardBounds by remember { mutableStateOf<Rect?>(null) }
    var selectedTaskForOptions by remember { mutableStateOf<Task?>(null) }
    var showTaskOptionsDialog by remember { mutableStateOf(false) }
    var isTaskOriginHidden by remember { mutableStateOf(false) }
    var taskToEdit by remember { mutableStateOf<Task?>(null) }
    var showEditTaskDialog by remember { mutableStateOf(false) }
    var selectedExamForDetail by remember { mutableStateOf<Exam?>(null) }
    var selectedExamCardBounds by remember { mutableStateOf<Rect?>(null) }
    var selectedExamForOptions by remember { mutableStateOf<Exam?>(null) }
    var showExamOptionsDialog by remember { mutableStateOf(false) }
    var isExamOriginHidden by remember { mutableStateOf(false) }
    var examToEdit by remember { mutableStateOf<Exam?>(null) }
    var showEditExamDialog by remember { mutableStateOf(false) }

    // Mandatory iOS-aligned Delete Confirmation Alerts
    var pendingDeleteTask by remember { mutableStateOf<Task?>(null) }
    var pendingDeleteExam by remember { mutableStateOf<Exam?>(null) }
    var pendingDeleteExtraClass by remember { mutableStateOf<ClassSession?>(null) }

    val context = LocalContext.current

    LaunchedEffect(viewModel) {
        viewModel.toastMessage.collect { message ->
            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
        }
    }

    var selectedClassForShift by remember { mutableStateOf<ClassSession?>(null) }
    var showShiftModal by remember { mutableStateOf(false) }

    var selectedHolidayForEdit by remember { mutableStateOf<Holiday?>(null) }
    var showHolidayDialog by remember { mutableStateOf(false) }

    var selectedClassForOptions by remember { mutableStateOf<ClassSession?>(null) }
    var activeAttendanceCardKey by remember { mutableStateOf<String?>(null) }
    var isAttendanceOriginHidden by remember { mutableStateOf(false) }
    var selectedCardBounds by remember { mutableStateOf<Rect?>(null) }
    var selectedBadgeBounds by remember { mutableStateOf<Rect?>(null) }
    var showOptionsDialog by remember { mutableStateOf(false) }
    var autoDismissJob by remember { mutableStateOf<Job?>(null) }

    val baseDate = remember { LocalDate.now() }
    val pagerState = rememberPagerState(initialPage = 5000) { 10000 }
    val dayPagerState = rememberPagerState(initialPage = 50000) { 100000 }

    var isProgrammaticScroll by remember { mutableStateOf(false) }

    val isWeekDragged by pagerState.interactionSource.collectIsDraggedAsState()
    val isDayDragged by dayPagerState.interactionSource.collectIsDraggedAsState()

    LaunchedEffect(selectedDate) {
        val selectedSunday = selectedDate.minusDays((selectedDate.dayOfWeek.value % 7).toLong())
        val baseSunday = baseDate.minusDays((baseDate.dayOfWeek.value % 7).toLong())
        val weeksBetween = java.time.temporal.ChronoUnit.DAYS.between(baseSunday, selectedSunday) / 7
        val targetWeekPage = 5000 + weeksBetween.toInt()

        val daysBetween = java.time.temporal.ChronoUnit.DAYS.between(baseDate, selectedDate)
        val targetDayPage = 50000 + daysBetween.toInt()

        val needWeekSync = pagerState.currentPage != targetWeekPage
        val needDaySync = dayPagerState.currentPage != targetDayPage

        if (needWeekSync || needDaySync) {
            isProgrammaticScroll = true
            try {
                coroutineScope {
                    if (needWeekSync) {
                        launch {
                            if (isWeekDragged) pagerState.scrollToPage(targetWeekPage)
                            else pagerState.animateScrollToPage(
                                page = targetWeekPage,
                                animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium)
                            )
                        }
                    }
                    if (needDaySync) {
                        launch {
                            if (isDayDragged) dayPagerState.scrollToPage(targetDayPage)
                            else dayPagerState.animateScrollToPage(
                                page = targetDayPage,
                                animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium)
                            )
                        }
                    }
                }
            } finally {
                isProgrammaticScroll = false
            }
        }
    }

    LaunchedEffect(pagerState.currentPage) {
        if (!isProgrammaticScroll) {
            val targetSunday = baseDate.plusWeeks((pagerState.currentPage - 5000).toLong())
                .let { d -> d.minusDays((d.dayOfWeek.value % 7).toLong()) }
            val currentOffset = selectedDate.dayOfWeek.value % 7
            val computedDate = targetSunday.plusDays(currentOffset.toLong())
            if (!computedDate.isEqual(selectedDate)) {
                viewModel.selectDate(computedDate)
            }
        }
    }

    LaunchedEffect(dayPagerState.currentPage) {
        if (!isProgrammaticScroll) {
            val computedDate = baseDate.plusDays((dayPagerState.currentPage - 50000).toLong())
            if (!computedDate.isEqual(selectedDate)) {
                viewModel.selectDate(computedDate)
            }
        }
    }

    val currentBackdrop = LocalBackdrop.current
    val homeCardsBackdrop = rememberLayerBackdrop()
    val combinedAttendanceBackdrop = rememberCombinedBackdrop(currentBackdrop, homeCardsBackdrop)
    val rootLiquidBackdrop = LocalLiquidGlassBackdrop.current ?: remember(currentBackdrop) {
        currentBackdrop.toLiquidGlassBackdrop()
    }
    val combinedAttendanceLiquidBackdrop = remember(combinedAttendanceBackdrop) {
        combinedAttendanceBackdrop.toLiquidGlassBackdrop()
    }
    val statusBarHeight = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val dateTitle = selectedDate.format(DateTimeFormatter.ofPattern("EEEE, d MMM", Locale.US))
    val isTodaySelected = selectedDate.isEqual(LocalDate.now())
    val coroutineScope = rememberCoroutineScope()
    val layoutDirection = LocalLayoutDirection.current

    val pageListStates = remember { mutableStateMapOf<Int, LazyListState>() }
    var headerBlockHeightPx by remember {
        mutableIntStateOf(with(density) { 138.dp.roundToPx() })
    }
    val headerBlockHeightDp = with(density) { headerBlockHeightPx.toDp() }
    val headerTopOffsetDp = statusBarHeight + 6.dp

    val spacerBottomGapPx = with(density) { 14.dp.toPx() }
    val statusBarHeightPx = with(density) { statusBarHeight.toPx() }
    val maxHeaderHidePx = headerBlockHeightPx.toFloat() + statusBarHeightPx + with(density) { 32.dp.toPx() }
    val fadeSpanPx = with(density) { 18.dp.toPx() }
    val inlineThresholdPx = with(density) { 14.dp.toPx() }
    val edgeSpanPx = with(density) { 20.dp.toPx() }

    fun LazyListState.computeHeaderScrollPx(): Float {
        return when {
            firstVisibleItemIndex == 0 -> firstVisibleItemScrollOffset.toFloat()
            firstVisibleItemIndex == 1 -> (headerBlockHeightPx.toFloat() + spacerBottomGapPx + firstVisibleItemScrollOffset.toFloat())
            else -> maxHeaderHidePx
        }.coerceIn(0f, maxHeaderHidePx)
    }

    val effectiveScrollPx by remember(headerBlockHeightPx, maxHeaderHidePx) {
        derivedStateOf {
            val currentPage = dayPagerState.currentPage
            val fraction = dayPagerState.currentPageOffsetFraction
            val adjacentPage = when {
                fraction > 0f -> currentPage + 1
                fraction < 0f -> currentPage - 1
                else -> currentPage
            }
            val currentScroll = pageListStates[currentPage]?.computeHeaderScrollPx() ?: 0f
            val adjacentScroll = pageListStates[adjacentPage]?.computeHeaderScrollPx() ?: 0f
            lerp(currentScroll, adjacentScroll, abs(fraction).coerceIn(0f, 1f))
        }
    }

    val largeTitleAlpha by remember {
        derivedStateOf {
            (1f - (effectiveScrollPx / fadeSpanPx)).coerceIn(0f, 1f)
        }
    }
    val navTitleVisible by remember {
        derivedStateOf {
            effectiveScrollPx < inlineThresholdPx
        }
    }
    val scrollEdgeProgress by animateFloatAsState(
        targetValue = (effectiveScrollPx / edgeSpanPx).coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 1f, stiffness = 750f),
        label = "HomeTopScrollEdge"
    )

    val headerVerticalScrollState = rememberScrollableState { delta ->
        val activeListState = pageListStates[dayPagerState.currentPage]
        activeListState?.dispatchRawDelta(delta) ?: 0f
    }

    val layoutSpec = LocalClassFlowLayoutSpec.current
    Box(modifier = modifier.fillMaxSize()) {
        // Scrollable Home canvas (Cards + Collapsing Header/Date Strip) captured cleanly behind CupertinoTopAppBar
        Box(
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(homeCardsBackdrop)
        ) {
            HorizontalPager(
                state = dayPagerState,
                modifier = Modifier
                    .fillMaxSize()
                    .clipToBounds()
            ) { page ->
                val targetDate = remember(page) { baseDate.plusDays((page - 50000).toLong()) }
                val pageListState = rememberLazyListState()
                DisposableEffect(page, pageListState) {
                    pageListStates[page] = pageListState
                    onDispose {
                        if (pageListStates[page] === pageListState) {
                            pageListStates.remove(page)
                        }
                    }
                }

                val classesForTargetDate = remember(targetDate, classes, attendance, activeSemester) {
                    val semester = activeSemester
                    if (semester != null) {
                        val dateStr = targetDate.toString()
                        if (dateStr < semester.startDate || dateStr > semester.endDate) {
                            return@remember emptyList<ClassSession>()
                        }
                        val activeClasses = classes.filter { it.isActiveOnDate(targetDate) }
                        val shiftedInClasses = attendance.filter { it.status == "shifted" && it.shiftedToDate == dateStr }
                            .mapNotNull { attRecord ->
                                val originalSession = classes.find { it.id == attRecord.classId } ?: return@mapNotNull null
                                val shiftedDay = targetDate.dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, Locale.US)
                                ClassSession(
                                    id = originalSession.id,
                                    courseId = originalSession.courseId,
                                    dayOfWeek = shiftedDay,
                                    startTime = attRecord.shiftedStartTime ?: originalSession.startTime,
                                    endTime = attRecord.shiftedEndTime ?: originalSession.endTime,
                                    room = attRecord.shiftedRoom ?: originalSession.room,
                                    semesterId = originalSession.semesterId
                                )
                            }
                        (activeClasses + shiftedInClasses).sortedBy { it.startTime }
                    } else {
                        emptyList()
                    }
                }

                val currentHoliday = remember(holidays, targetDate) { holidays.find { it.date == targetDate.toString() } }
                val isHolidayTargetDay = currentHoliday != null
                val isAcademicHolidayDay = remember(currentHoliday) { currentHoliday?.isAcademic == true }

                val targetDateStr = targetDate.toString()
                val isTodayTarget = targetDate.isEqual(LocalDate.now())
                val tasksForTargetDate = remember(tasks, targetDateStr, isTodayTarget) {
                    tasks.filter { task ->
                        task.dueDate == targetDateStr ||
                            (isTodayTarget && task.dueDate.isNullOrBlank() && task.status.equals("pending", ignoreCase = true))
                    }
                }
                val examsForTargetDate = remember(exams, targetDateStr) {
                    exams.filter { it.examDate == targetDateStr }
                }
                val overdueTasks = remember(tasks, targetDate) {
                    if (targetDate.isEqual(LocalDate.now())) {
                        tasks.filter { task ->
                            task.status.equals("pending", ignoreCase = true) &&
                                !task.dueDate.isNullOrBlank() &&
                                try { LocalDate.parse(task.dueDate.trim()).isBefore(LocalDate.now()) } catch (_: Exception) { false }
                        }
                    } else emptyList()
                }

                val hasNothingForDay = classesForTargetDate.isEmpty() &&
                    tasksForTargetDate.isEmpty() &&
                    examsForTargetDate.isEmpty() &&
                    currentHoliday == null &&
                    overdueTasks.isEmpty()

                if (hasNothingForDay) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        LazyColumn(
                            state = pageListState,
                            modifier = Modifier
                                .responsiveMaxWidth(layoutSpec.contentMaxWidth)
                                .fillMaxHeight(),
                            contentPadding = PaddingValues(
                                top = headerTopOffsetDp,
                                start = layoutSpec.horizontalPadding,
                                end = layoutSpec.horizontalPadding,
                                bottom = layoutSpec.bottomScrollPadding
                            )
                        ) {
                            item(key = "home_empty_spacer_$targetDateStr") {
                                Spacer(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(headerBlockHeightDp)
                                )
                            }
                            item(key = "home_empty_card_$targetDateStr") {
                                Box(
                                    modifier = Modifier
                                        .fillParentMaxHeight(0.66f)
                                        .fillMaxWidth(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    EmptyDayCelebrationCard(
                                        isHoliday = isHolidayTargetDay,
                                        holidayTitle = currentHoliday?.reason,
                                        date = targetDate,
                                        modifier = if (isHolidayTargetDay) {
                                            Modifier.clickable {
                                                selectedHolidayForEdit = currentHoliday
                                                showHolidayDialog = true
                                            }
                                        } else Modifier
                                    )
                                }
                            }
                        }
                    }
                } else {
                    HomeChronologicalTimeline(
                        targetDate = targetDate,
                        currentHoliday = currentHoliday,
                        isAcademicHolidayDay = isAcademicHolidayDay,
                        classesForTargetDate = classesForTargetDate,
                        tasksForTargetDate = tasksForTargetDate,
                        examsForTargetDate = examsForTargetDate,
                        overdueTasks = overdueTasks,
                        courses = courses,
                        attendance = attendance,
                        onHolidayClick = {
                            selectedHolidayForEdit = currentHoliday
                            showHolidayDialog = true
                        },
                        onClassClick = { session, bounds, cardKey ->
                            selectedCardBounds = bounds
                            val isPillBounds = bounds.height > 0f && bounds.height <= with(density) { 48.dp.toPx() }
                            selectedBadgeBounds = if (isPillBounds) {
                                bounds
                            } else {
                                with(density) {
                                    Rect(
                                        left = bounds.right - 92.dp.toPx(),
                                        top = bounds.top + 12.dp.toPx(),
                                        right = bounds.right - 14.dp.toPx(),
                                        bottom = bounds.top + 40.dp.toPx()
                                    )
                                }
                            }
                            activeAttendanceCardKey = cardKey
                            selectedClassForOptions = session
                            showOptionsDialog = true
                        },
                        hiddenClassSessionKey = if (isAttendanceOriginHidden) activeAttendanceCardKey else null,
                        hiddenTaskId = if (isTaskOriginHidden) selectedTaskForOptions?.id else null,
                        hiddenExamId = if (isExamOriginHidden) selectedExamForOptions?.id else null,
                        onHolidayBlockedClassClick = {
                            Toast.makeText(context, "Academic holiday — no class scheduled today.", Toast.LENGTH_SHORT).show()
                        },
                        onToggleTask = { task -> viewModel.toggleTaskStatus(task) },
                        onTaskOptionsClick = { task, bounds ->
                            selectedTaskCardBounds = bounds
                            selectedTaskForOptions = task
                            showTaskOptionsDialog = true
                        },
                        onToggleExam = { exam -> viewModel.toggleExamCompleted(exam) },
                        onExamOptionsClick = { exam, bounds ->
                            selectedExamCardBounds = bounds
                            selectedExamForOptions = exam
                            showExamOptionsDialog = true
                        },
                        listState = pageListState,
                        topContentPadding = headerTopOffsetDp,
                        topSpacerHeight = headerBlockHeightDp
                    )
                }
            }

            // Collapsing iOS-style InlineLarge Title + Liquid Glass 7-Day Date Capsule
            val isDarkTheme = ThemeState.isDark
            val dateCapsuleShape = remember { LiquidRoundedRectangle(32.dp) }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = headerTopOffsetDp)
                    .graphicsLayer {
                        translationY = -effectiveScrollPx
                    }
                    .scrollable(
                        state = headerVerticalScrollState,
                        orientation = Orientation.Vertical,
                        reverseDirection = ScrollableDefaults.reverseDirection(layoutDirection, Orientation.Vertical, false),
                        flingBehavior = ScrollableDefaults.flingBehavior()
                    )
                    .onSizeChanged { size ->
                        if (size.height > 0 && size.height != headerBlockHeightPx) {
                            headerBlockHeightPx = size.height
                        }
                    },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .responsiveMaxWidth(layoutSpec.contentMaxWidth)
                        .heightIn(min = 44.dp)
                        .padding(
                            start = if (layoutSpec.isSmallWidth) 14.dp else 20.dp,
                            end = if (layoutSpec.isSmallWidth) {
                                if (!isTodaySelected) 128.dp else 62.dp
                            } else {
                                if (!isTodaySelected) 144.dp else 72.dp
                            }
                        )
                        .graphicsLayer { alpha = largeTitleAlpha },
                    contentAlignment = Alignment.CenterStart
                ) {
                    Text(
                        text = dateTitle,
                        fontSize = layoutSpec.titleFontSize,
                        fontWeight = FontWeight.Bold,
                        fontFamily = InterFontFamily,
                        letterSpacing = (-0.6).sp,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Box(
                    modifier = Modifier
                        .responsiveMaxWidth(
                            if (layoutSpec.isTabletOrFoldable) 580.dp else Dp.Unspecified
                        )
                        .padding(horizontal = layoutSpec.horizontalPadding)
                        .drawLiquidGlass(
                            backdrop = rootLiquidBackdrop,
                            shape = { dateCapsuleShape },
                            specular = if (LiquidGlass.supportsRefraction) null else {
                                { ios27FallbackSpecular(!isDarkTheme) }
                            },
                            depthShadow = {
                                LiquidDepthShadow(
                                    radius = 8.dp,
                                    offset = DpOffset(0.dp, 3.dp),
                                    color = Color.Black.copy(alpha = if (isDarkTheme) 0.25f else 0.08f)
                                )
                            },
                            effects = {
                                applyIos27RegularGlass(
                                    density = density,
                                    isLightTheme = !isDarkTheme,
                                    tint = if (isDarkTheme) Color.Transparent else Color.White,
                                    tintAmount = if (isDarkTheme) 0f else 0.50f,
                                    frostDp = if (isDarkTheme) 5.dp else 8.dp,
                                    refractionHeightDp = 12.dp,
                                    refractionAmountDp = 24.dp,
                                    lightIntensity = if (isDarkTheme) 0.45f else 0.50f,
                                    contourStrength = if (isDarkTheme) 0.34f else 0.25f,
                                    bevelShadowStrength = 0.03f,
                                    rimWrap = 0.14f,
                                )
                            },
                            onDrawSurface = if (LiquidGlass.supportsRefraction) null else {
                                {
                                    drawRect(
                                        if (isDarkTheme) Color(0xFF1F1F21).copy(alpha = 0.85f)
                                        else Color.White.copy(alpha = 0.90f)
                                    )
                                }
                            }
                        )
                        .clip(dateCapsuleShape)
                ) {
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) { page ->
                        val weekStart = remember(page) {
                            baseDate.plusWeeks((page - 5000).toLong())
                                .let { d -> d.minusDays((d.dayOfWeek.value % 7).toLong()) }
                        }
                        val weekDays = remember(weekStart) { (0..6).map { weekStart.plusDays(it.toLong()) } }
                        val weekStartOffsetFromBase = remember(weekStart, baseDate) {
                            java.time.temporal.ChronoUnit.DAYS.between(baseDate, weekStart).toFloat()
                        }

                        LiquidWeekSelector(
                            weekDays = weekDays,
                            selectedDate = selectedDate,
                            onDateSelected = { date -> viewModel.selectDate(date) },
                            backdrop = currentBackdrop,
                            swipeDayPositionProvider = {
                                if (!isProgrammaticScroll && dayPagerState.isScrollInProgress) {
                                    (dayPagerState.currentPage - 50000) +
                                        dayPagerState.currentPageOffsetFraction -
                                        weekStartOffsetFromBase
                                } else {
                                    null
                                }
                            }
                        )
                    }
                }
            }
        }

        // Floating iOS 26/27 CupertinoTopAppBar: collapses "Monday, 14 Dec" inline with progressive blur
        // and hosts the independent Liquid Glass [Today] pill (when away from today) & [✦] Flow AI orb.
        CupertinoTopAppBar(
            title = dateTitle,
            scrollEdgeProgress = scrollEdgeProgress,
            navTitleVisible = navTitleVisible,
            backdrop = combinedAttendanceBackdrop,
            modifier = Modifier.align(Alignment.TopCenter),
            actions = {
                Row(
                    modifier = Modifier.padding(end = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AnimatedVisibility(
                        visible = !isTodaySelected,
                        enter = scaleIn(
                            initialScale = 0.72f,
                            animationSpec = spring(0.76f, Spring.StiffnessMediumLow)
                        ) + fadeIn(),
                        exit = scaleOut(
                            targetScale = 0.72f,
                            animationSpec = spring(0.84f, Spring.StiffnessMedium)
                        ) + fadeOut()
                    ) {
                        LiquidHeaderTextPillButton(
                            text = "Today",
                            liquidBackdrop = combinedAttendanceLiquidBackdrop,
                            height = 44.dp,
                            horizontalPadding = 15.dp,
                            onClick = {
                                viewModel.selectToday()
                                coroutineScope.launch {
                                    pageListStates[50000]?.animateScrollToItem(0)
                                }
                            }
                        )
                    }

                    LiquidFlowAiOrbButton(
                        liquidBackdrop = combinedAttendanceLiquidBackdrop,
                        onClick = onOpenFlowAi
                    )
                }
            }
        )
    }

    CompositionLocalProvider(
        LocalBackdrop provides combinedAttendanceBackdrop,
        LocalLiquidGlassBackdrop provides combinedAttendanceLiquidBackdrop
    ) {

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

        val activeTask = selectedTaskForOptions
        val activeTaskCourse = courses.find { it.id == activeTask?.courseId }
        val activeTaskIsOverdue = remember(activeTask) {
            if (activeTask == null || activeTask.status.equals("completed", ignoreCase = true)) {
                false
            } else {
                val due = activeTask.dueDate?.trim()
                if (due.isNullOrBlank()) false
                else runCatching { LocalDate.parse(due).isBefore(LocalDate.now()) }.getOrDefault(false)
            }
        }
        TaskActionDialog(
            visible = showTaskOptionsDialog && activeTask != null,
            isCompleted = activeTask?.status.equals("completed", ignoreCase = true),
            isOverdue = activeTaskIsOverdue,
            courseColorHex = activeTaskCourse?.color,
            anchorBounds = selectedTaskCardBounds,
            onOriginVisibilityChanged = { isTaskOriginHidden = it },
            onDismissFinished = {
                isTaskOriginHidden = false
                selectedTaskForOptions = null
            },
            backdrop = combinedAttendanceBackdrop,
            modifier = Modifier.zIndex(9999f),
            onDismissRequest = {
                showTaskOptionsDialog = false
            },
            onToggleComplete = {
                activeTask?.let { viewModel.toggleTaskStatus(it) }
                showTaskOptionsDialog = false
            },
            onEdit = {
                showTaskOptionsDialog = false
                if (activeTask != null) {
                    taskToEdit = activeTask
                    showEditTaskDialog = true
                }
            },
            onOpenCourse = activeTask?.courseId?.let { courseId ->
                {
                    showTaskOptionsDialog = false
                    onCourseClick(courseId)
                }
            },
            onDelete = {
                showTaskOptionsDialog = false
                if (activeTask != null) pendingDeleteTask = activeTask
            }
        )

        val activeExamForOptions = selectedExamForOptions
        ExamActionDialog(
            visible = showExamOptionsDialog && activeExamForOptions != null,
            isCompleted = activeExamForOptions?.isCompleted == true,
            anchorBounds = selectedExamCardBounds,
            onOriginVisibilityChanged = { isExamOriginHidden = it },
            onDismissFinished = {
                isExamOriginHidden = false
                selectedExamForOptions = null
            },
            backdrop = combinedAttendanceBackdrop,
            modifier = Modifier.zIndex(9999f),
            onDismissRequest = {
                showExamOptionsDialog = false
            },
            onToggleComplete = {
                activeExamForOptions?.let { viewModel.toggleExamCompleted(it) }
                showExamOptionsDialog = false
            },
            onViewDetails = {
                showExamOptionsDialog = false
                selectedExamForDetail = activeExamForOptions
            },
            onEdit = {
                showExamOptionsDialog = false
                if (activeExamForOptions != null) {
                    examToEdit = activeExamForOptions
                    showEditExamDialog = true
                }
            },
            onOpenCourse = activeExamForOptions?.courseId?.let { courseId ->
                {
                    showExamOptionsDialog = false
                    onCourseClick(courseId)
                }
            },
            onDelete = {
                showExamOptionsDialog = false
                if (activeExamForOptions != null) pendingDeleteExam = activeExamForOptions
            }
        )

        if (showEditExamDialog && examToEdit != null) {
            AddExamLiquidDialog(
                visible = showEditExamDialog,
                courses = courses,
                examToEdit = examToEdit,
                backdrop = combinedAttendanceBackdrop,
                onDismissRequest = {
                    showEditExamDialog = false
                    examToEdit = null
                },
                onAddExam = { _, _, _, _, _, _, _, _ -> },
                onUpdateExam = { updated ->
                    viewModel.updateExam(updated)
                    showEditExamDialog = false
                    examToEdit = null
                },
                onDeleteExam = { target ->
                    showEditExamDialog = false
                    examToEdit = null
                    pendingDeleteExam = target
                }
            )
        }

        if (showEditTaskDialog && taskToEdit != null) {
            AddTaskLiquidDialog(
                visible = showEditTaskDialog,
                courses = courses,
                taskToEdit = taskToEdit,
                backdrop = combinedAttendanceBackdrop,
                onDismissRequest = {
                    showEditTaskDialog = false
                    taskToEdit = null
                },
                onAddTask = { _, _, _, _, _ -> },
                onUpdateTask = { task, title, desc, courseId, dueDate, dueTime ->
                    viewModel.updateTask(task, title, desc, courseId, dueDate, dueTime)
                    showEditTaskDialog = false
                    taskToEdit = null
                },
                onUpdateTaskWithPriority = { task, title, desc, courseId, dueDate, dueTime, priority ->
                    viewModel.updateTask(task, title, desc, courseId, dueDate, dueTime, priority)
                    showEditTaskDialog = false
                    taskToEdit = null
                }
            )
        }

        val classSession = selectedClassForOptions
        val dateStr = selectedDate.toString()
        val attendanceRecord = remember(attendance, classSession, selectedDate) {
            if (classSession != null) attendance.find { it.classId == classSession.id && it.date == dateStr } else null
        }
        val shiftedInRecord = remember(attendance, classSession, selectedDate) {
            if (classSession != null) attendance.find { it.classId == classSession.id && it.shiftedToDate == dateStr && it.status == "shifted" } else null
        }
        val currentStatus = attendanceRecord?.status
        val isFuture = selectedDate.isAfter(LocalDate.now())
        val currentCourseId = classSession?.courseId
        val sessionTime = classSession?.let { "${it.startTime.take(5)}–${it.endTime.take(5)}" } ?: ""
        val sessionAttachments = remember(allAttachments, currentCourseId, dateStr) {
            if (currentCourseId != null) {
                allAttachments.filter { att -> att.courseId == currentCourseId && (att.attachedDate == null || att.attachedDate == dateStr) }
            } else emptyList()
        }
        val currentCourse = remember(courses, currentCourseId) { courses.find { it.id == currentCourseId } }

        androidx.compose.runtime.key(activeAttendanceCardKey) {
            AttendanceDialog(
                currentStatus = currentStatus,
                isFuture = isFuture,
                visible = showOptionsDialog && classSession != null,
                anchorBounds = selectedBadgeBounds ?: selectedCardBounds,
                courseName = currentCourse?.shortName?.ifBlank { currentCourse.name } ?: currentCourse?.name,
                courseColorHex = currentCourse?.color,
                sessionTime = sessionTime,
                sessionRoom = classSession?.room,
                isExtraClass = classSession?.isExtra ?: false,
                isShiftedIn = shiftedInRecord != null,
                onDeleteExtraClass = {
                    showOptionsDialog = false
                    if (classSession != null) pendingDeleteExtraClass = classSession
                },
                backdrop = combinedAttendanceBackdrop,
                modifier = Modifier.zIndex(9999f),
                onDismissRequest = {
                    autoDismissJob?.cancel()
                    showOptionsDialog = false
                },
                onOriginVisibilityChanged = { hidden ->
                    isAttendanceOriginHidden = hidden
                },
                onDismissFinished = {
                    isAttendanceOriginHidden = false
                    activeAttendanceCardKey = null
                    selectedClassForOptions = null
                },
                onMarkAttendance = { status ->
                    if (classSession != null) {
                        viewModel.markAttendance(classSession.id, classSession.courseId, dateStr, status)
                        autoDismissJob?.cancel()
                        showOptionsDialog = false
                    }
                },
                onClearAttendance = {
                    if (classSession != null) {
                        viewModel.removeAttendance(classSession.id, dateStr)
                        autoDismissJob?.cancel()
                        showOptionsDialog = false
                    }
                },
                onShiftClick = {
                    if (classSession != null) {
                        selectedClassForShift = classSession
                        showShiftModal = true
                        showOptionsDialog = false
                    }
                },
                onRestoreShift = {
                    if (classSession != null) {
                        viewModel.restoreShiftClassSession(classSession, selectedDate)
                        showOptionsDialog = false
                    }
                },
                onCourseDetailsClick = {
                    val courseId = classSession?.courseId
                    showOptionsDialog = false
                    if (!courseId.isNullOrBlank()) {
                        onCourseClick(courseId)
                    }
                },
                attachments = sessionAttachments,
                onAddAttachment = { uri ->
                    if (classSession != null) {
                        viewModel.addAttachmentForSession(classSession.courseId, uri, context, dateStr, sessionTime)
                    }
                },
                onDeleteAttachment = { att -> viewModel.deleteAttachment(att) }
            )
        }

        val shiftSession = selectedClassForShift
        val shiftCourse = remember(courses, shiftSession?.courseId) {
            courses.find { it.id == shiftSession?.courseId }
        }
        val isShiftSessionAlreadyShifted = remember(attendance, shiftSession?.id, selectedDate) {
            shiftSession != null && attendance.any {
                it.classId == shiftSession.id &&
                    it.status == "shifted" &&
                    (it.date == selectedDate.toString() || it.shiftedToDate == selectedDate.toString())
            }
        }
        ShiftClassLiquidDialog(
            visible = showShiftModal && shiftSession != null,
            classSession = shiftSession,
            course = shiftCourse,
            initialDate = selectedDate,
            existingClasses = classes,
            courses = courses,
            isAlreadyShifted = isShiftSessionAlreadyShifted,
            onRestoreOriginal = {
                if (shiftSession != null) {
                    viewModel.restoreShiftClassSession(shiftSession, selectedDate)
                }
            },
            onDismissRequest = { showShiftModal = false },
            onConfirmShift = { newDate, start, end, room ->
                if (shiftSession != null) {
                    viewModel.shiftClassSession(shiftSession, selectedDate, newDate, start, end, room)
                }
            }
        )

        if (showHolidayDialog) {
            AddHolidayLiquidDialog(
                visible = true,
                holidays = holidays,
                initialDate = selectedDate,
                initialHoliday = selectedHolidayForEdit,
                onDismissRequest = {
                    showHolidayDialog = false
                    selectedHolidayForEdit = null
                },
                onAddHoliday = { date, reason, isAcademic ->
                    viewModel.addHoliday(date, reason, isAcademic)
                    showHolidayDialog = false
                    selectedHolidayForEdit = null
                },
                onUpdateHoliday = { holiday ->
                    viewModel.updateHoliday(holiday)
                    showHolidayDialog = false
                    selectedHolidayForEdit = null
                },
                onRemoveHoliday = { holiday ->
                    viewModel.removeHoliday(holiday)
                    if (selectedHolidayForEdit?.id == holiday.id) {
                        showHolidayDialog = false
                        selectedHolidayForEdit = null
                    }
                },
                backdrop = combinedAttendanceBackdrop
            )
        }

        // Delete Confirmation Alerts
        pendingDeleteTask?.let { target ->
            LiquidDeleteConfirmationDialog(
                title = "Delete Task?",
                message = "Are you sure you want to delete \"${target.title}\"? This action cannot be undone.",
                onConfirm = { viewModel.deleteTask(target) },
                onDismiss = { pendingDeleteTask = null }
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

        pendingDeleteExtraClass?.let { target ->
            LiquidDeleteConfirmationDialog(
                title = "Delete Extra Class?",
                message = "Remove this extra lecture session from your timetable?",
                onConfirm = { viewModel.deleteClassSession(target) },
                onDismiss = { pendingDeleteExtraClass = null }
            )
        }
    }
}

@Composable
fun EmptyDayCelebrationCard(
    isHoliday: Boolean,
    holidayTitle: String?,
    date: LocalDate = LocalDate.now(),
    modifier: Modifier = Modifier,
    @Suppress("UNUSED_PARAMETER") backdrop: Backdrop = LocalBackdrop.current
) {
    val accentColor = if (isHoliday) NeonGreen else TextMuted.copy(alpha = 0.72f)
    val iconImage = if (isHoliday) Icons.Default.WbSunny else Icons.Default.AutoAwesome
    val dayLabel = remember(date) {
        date.format(DateTimeFormatter.ofPattern("EEE, d MMM", Locale.US))
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = iconImage,
            contentDescription = null,
            tint = accentColor,
            modifier = Modifier.size(38.dp)
        )

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(
                text = if (isHoliday) "Enjoy your holiday!" else "No classes or deadlines for $dayLabel",
                color = TextPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )
            if (isHoliday && !holidayTitle.isNullOrBlank()) {
                Text(
                    text = holidayTitle,
                    color = NeonGreen,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center
                )
            }
            Text(
                text = "Swipe left or right to switch days",
                color = TextMuted,
                fontSize = 13.sp,
                fontWeight = FontWeight.Normal,
                textAlign = TextAlign.Center
            )
        }
    }
}
