package com.anish18.classflow.features.navigation

import android.content.Context
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import com.anish18.classflow.core.data.model.Attendance
import com.anish18.classflow.core.data.model.ClassSession
import com.anish18.classflow.core.data.model.Course
import com.anish18.classflow.core.data.model.Exam
import com.anish18.classflow.core.data.model.Holiday
import com.anish18.classflow.core.data.model.Semester
import com.anish18.classflow.core.data.model.Task
import com.anish18.classflow.core.data.repository.AppSettings
import com.anish18.classflow.core.data.repository.ExamRepository
import com.anish18.classflow.core.data.repository.TimetableRepository
import com.anish18.classflow.core.designsystem.components.AddSemesterLiquidDialog
import com.anish18.classflow.core.designsystem.components.AppBottomBar
import com.anish18.classflow.core.designsystem.components.BackgroundMesh
import com.anish18.classflow.core.designsystem.components.GlobalUndoManager
import com.anish18.classflow.core.designsystem.components.LiquidDialog
import com.anish18.classflow.core.designsystem.components.LiquidFloatingActionOrb
import com.anish18.classflow.core.designsystem.components.LiquidSearchMenu
import com.anish18.classflow.core.designsystem.components.LocalBackdrop
import com.anish18.classflow.core.designsystem.components.LocalLiquidGlassBackdrop
import com.anish18.classflow.core.designsystem.components.LocalUndoManager
import com.anish18.classflow.core.designsystem.components.MorphingActionOrbIcon
import com.anish18.classflow.core.designsystem.components.MorphingAddActionMenu
import com.anish18.classflow.core.designsystem.glass.agsl.LiquidGlassBackdrop
import com.anish18.classflow.core.designsystem.glass.agsl.components.BarOrbUnionChrome
import com.anish18.classflow.core.designsystem.glass.agsl.sources.liquidGlassLayer
import com.anish18.classflow.core.designsystem.glass.agsl.sources.rememberLiquidCanvasSource
import com.anish18.classflow.core.designsystem.glass.agsl.sources.rememberLiquidGlassLayer
import com.anish18.classflow.core.designsystem.glass.agsl.sources.rememberLiquidMergedSource
import com.anish18.classflow.core.designsystem.glass.engine.backdrops.layerBackdrop
import com.anish18.classflow.core.designsystem.glass.engine.backdrops.rememberCombinedBackdrop
import com.anish18.classflow.core.designsystem.glass.engine.backdrops.rememberLayerBackdrop
import com.anish18.classflow.core.designsystem.layout.LocalClassFlowLayoutSpec
import com.anish18.classflow.core.designsystem.layout.rememberClassFlowLayoutSpec
import com.anish18.classflow.core.designsystem.layout.responsiveMaxWidth
import com.anish18.classflow.core.designsystem.theme.*
import com.anish18.classflow.features.about.AboutScreen
import com.anish18.classflow.features.coursedetail.CourseDetailScreen
import com.anish18.classflow.features.courses.AddClassLiquidDialog
import com.anish18.classflow.features.courses.AddCourseLiquidDialog
import com.anish18.classflow.features.courses.CoursesScreen
import com.anish18.classflow.features.deadlines.AddExamLiquidDialog
import com.anish18.classflow.features.deadlines.AddTaskLiquidDialog
import com.anish18.classflow.features.flowai.FlowAiScreen
import com.anish18.classflow.features.help.HelpScreen
import com.anish18.classflow.features.holidays.AddHolidayLiquidDialog
import com.anish18.classflow.features.home.HomeScreen
import com.anish18.classflow.features.onboarding.OnboardingScreen
import com.anish18.classflow.features.schedule.ScheduleScreen
import com.anish18.classflow.features.settings.SettingsScreen
import java.util.UUID
import javax.inject.Inject
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * MainViewModel bridging AppSettings, undoManager, and creation flows
 * via Hilt for standalone add controls and system-level interactions.
 */
@HiltViewModel
class MainViewModel @Inject constructor(
    val appSettings: AppSettings,
    val undoManager: GlobalUndoManager,
    val repository: TimetableRepository,
    val examRepository: ExamRepository,
    @ApplicationContext val context: Context
) : ViewModel() {
    private val _toastMessage = MutableSharedFlow<String>()
    val toastMessage = _toastMessage.asSharedFlow()

    val courses: StateFlow<List<Course>> = repository.activeCoursesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val classes: StateFlow<List<ClassSession>> = repository.activeClassesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val holidays: StateFlow<List<Holiday>> = repository.allHolidaysFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun addCourse(
        name: String,
        shortName: String,
        professor: String,
        credits: Int,
        room: String,
        colorHex: String,
        professorEmail: String? = null,
        professorPhone: String? = null,
        syllabusUrl: String? = null,
        notes: String? = null
    ) {
        viewModelScope.launch {
            val semesterId = repository.getActiveSemester()?.id ?: run {
                _toastMessage.emit("Please create or select an active semester first.")
                return@launch
            }
            val newCourse = Course(
                id = UUID.randomUUID().toString(),
                name = name,
                shortName = shortName,
                professor = professor,
                credits = credits,
                room = room,
                color = colorHex,
                semesterId = semesterId,
                professorEmail = professorEmail,
                professorPhone = professorPhone,
                syllabusUrl = syllabusUrl,
                notes = notes
            )
            repository.insertCourse(newCourse)
        }
    }

    fun addClassSession(
        courseId: String,
        dayOfWeek: String,
        startTime: String,
        endTime: String,
        room: String?,
        repeatMode: String = "weekly",
        extraDate: String? = null,
        buildingBlock: String? = null,
        floor: String? = null
    ) {
        viewModelScope.launch {
            val semesterId = repository.getActiveSemester()?.id ?: run {
                _toastMessage.emit("Please create or select an active semester first.")
                return@launch
            }
            val isExtra = (repeatMode == "once")
            val newSession = ClassSession(
                id = UUID.randomUUID().toString(),
                courseId = courseId,
                dayOfWeek = dayOfWeek,
                startTime = startTime,
                endTime = endTime,
                room = room,
                semesterId = semesterId,
                buildingBlock = buildingBlock,
                floor = floor,
                repeatMode = repeatMode,
                isExtra = isExtra,
                extraDate = extraDate
            )
            repository.insertClass(newSession)
            if (!room.isNullOrBlank()) {
                appSettings.addRecentRoom(room)
            }
        }
    }

    fun addCourseAndClassSession(
        courseName: String,
        courseShortName: String,
        professor: String,
        colorHex: String,
        dayOfWeek: String,
        startTime: String,
        endTime: String,
        room: String?,
        repeatMode: String = "weekly",
        extraDate: String? = null,
        buildingBlock: String? = null,
        floor: String? = null
    ) {
        viewModelScope.launch {
            val semesterId = repository.getActiveSemester()?.id ?: run {
                _toastMessage.emit("Please create or select an active semester first.")
                return@launch
            }
            val courseId = UUID.randomUUID().toString()
            val newCourse = Course(
                id = courseId,
                name = courseName.trim(),
                shortName = courseShortName.trim(),
                professor = professor.trim(),
                credits = 3,
                room = room?.trim() ?: "",
                color = colorHex,
                semesterId = semesterId
            )
            repository.insertCourse(newCourse)
            val newSession = ClassSession(
                id = UUID.randomUUID().toString(),
                courseId = courseId,
                dayOfWeek = dayOfWeek,
                startTime = startTime,
                endTime = endTime,
                room = room,
                semesterId = semesterId,
                buildingBlock = buildingBlock,
                floor = floor,
                repeatMode = repeatMode,
                isExtra = (repeatMode == "once"),
                extraDate = extraDate
            )
            repository.insertClass(newSession)
            if (!room.isNullOrBlank()) {
                appSettings.addRecentRoom(room)
            }
        }
    }

    fun addTask(title: String, desc: String?, courseId: String?, dueDate: String?, dueTime: String?, priority: String = "medium") {
        viewModelScope.launch {
            val task = Task(
                id = UUID.randomUUID().toString(),
                courseId = courseId,
                title = title.trim(),
                description = desc?.trim()?.ifEmpty { null },
                dueDate = dueDate?.ifEmpty { null },
                dueTime = dueTime?.ifEmpty { null },
                priority = priority,
                status = "pending",
                createdAt = java.time.Instant.now().toString()
            )
            repository.insertTask(task)
        }
    }

    fun addExam(
        title: String,
        examType: String,
        courseId: String?,
        examDate: String,
        examTime: String,
        location: String?,
        notes: String?,
        reminderMinutesBefore: Int = 60
    ) {
        viewModelScope.launch {
            val semesterId = repository.getActiveSemester()?.id ?: run {
                _toastMessage.emit("Please create or select an active semester first.")
                return@launch
            }
            val exam = Exam(
                title = title.trim(),
                examType = examType,
                courseId = courseId,
                examDate = examDate,
                examTime = examTime,
                location = location?.trim()?.ifEmpty { null },
                notes = notes?.trim()?.ifEmpty { null },
                semesterId = semesterId,
                reminderMinutesBefore = reminderMinutesBefore.coerceAtLeast(5)
            )
            examRepository.addExam(exam)
        }
    }

    fun addHoliday(date: String, reason: String, isAcademic: Boolean = true) {
        viewModelScope.launch {
            repository.addHoliday(date, reason, isAcademic)
        }
    }

    fun updateHoliday(holiday: Holiday) {
        viewModelScope.launch {
            repository.insertHoliday(holiday)
        }
    }

    fun removeHoliday(holiday: Holiday) {
        viewModelScope.launch {
            repository.removeHoliday(holiday)
        }
    }

    fun addSemester(name: String, startDate: String, endDate: String, setAsActive: Boolean = false) {
        viewModelScope.launch {
            val isFirst = repository.allSemestersFlow.first().isEmpty()
            val makeActive = isFirst || setAsActive
            val newId = UUID.randomUUID().toString()
            val newSemester = Semester(
                id = newId,
                name = name,
                startDate = startDate,
                endDate = endDate,
                isActive = makeActive
            )
            repository.insertSemester(newSemester)
            if (makeActive) {
                repository.setActiveSemester(newId)
            }
        }
    }
}

@Composable
fun MainScreen(
    @Suppress("UNUSED_PARAMETER") backgroundStyle: String,
    modifier: Modifier = Modifier,
    initialRoute: String? = null,
    onRouteConsumed: () -> Unit = {}
) {
    val mainViewModel: MainViewModel = hiltViewModel()
    val appSettings: AppSettings = mainViewModel.appSettings
    val undoManager: GlobalUndoManager = mainViewModel.undoManager
    val hasSeenOnboarding by appSettings.hasSeenOnboarding.collectAsStateWithLifecycle()

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    val courses by mainViewModel.courses.collectAsStateWithLifecycle()
    val classes by mainViewModel.classes.collectAsStateWithLifecycle()
    val holidays by mainViewModel.holidays.collectAsStateWithLifecycle()
    val context = androidx.compose.ui.platform.LocalContext.current

    LaunchedEffect(mainViewModel) {
        mainViewModel.toastMessage.collect { message ->
            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
        }
    }

    var isAddMenuOpen by remember { mutableStateOf(false) }
    var showAddClassDialog by rememberSaveable { mutableStateOf(false) }
    var showAddCourseDialog by rememberSaveable { mutableStateOf(false) }
    var showAddExamDialog by rememberSaveable { mutableStateOf(false) }
    var showAddTaskDialog by rememberSaveable { mutableStateOf(false) }
    var showAddHolidayDialog by rememberSaveable { mutableStateOf(false) }
    var showAddSemesterDialog by rememberSaveable { mutableStateOf(false) }
    var showFlowAiSheet by rememberSaveable { mutableStateOf(false) }
    var activeCourseDetailId by rememberSaveable { mutableStateOf<String?>(null) }
    var addActionAnchorBounds by remember { mutableStateOf<Rect?>(null) }
    var settingsSearchQuery by rememberSaveable { mutableStateOf("") }
    var isSettingsSearchOpen by rememberSaveable { mutableStateOf(false) }

    // True while any creation dialog is visible — used to suppress the FAB so it
    // doesn't bleed through the dialog glass at the bottom of the screen.
    val isAnyDialogOpen = showAddClassDialog || showAddCourseDialog ||
            showAddExamDialog || showAddTaskDialog || showAddHolidayDialog ||
            showAddSemesterDialog || showFlowAiSheet || activeCourseDetailId != null || ThemeState.isDialogOpen

    LaunchedEffect(currentRoute) {
        ThemeState.resetDialogs()
        isAddMenuOpen = false
        if (currentRoute != Screen.Settings.route) {
            isSettingsSearchOpen = false
            settingsSearchQuery = ""
        }
    }

    BackHandler(enabled = isAddMenuOpen || (isSettingsSearchOpen && currentRoute == Screen.Settings.route)) {
        if (isSettingsSearchOpen && currentRoute == Screen.Settings.route) {
            isSettingsSearchOpen = false
            settingsSearchQuery = ""
        } else {
            isAddMenuOpen = false
        }
    }

    val currentInitialRoute by rememberUpdatedState(initialRoute)
    LaunchedEffect(currentInitialRoute) {
        currentInitialRoute?.let { route ->
            val targetRoute = if (route == "tasks" || route == Screen.Tasks.route) Screen.Home.route else route
            navController.navigate(targetRoute) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
            onRouteConsumed()
        }
    }

    val tabRoutes = listOf(
        Screen.Home.route,
        Screen.WeekView.route,
        Screen.Classes.route,
        Screen.Settings.route
    )

    val navigationItems = listOf(
        Screen.Home,
        Screen.WeekView,
        Screen.Classes,
        Screen.Settings
    )

    var lastSelectedTabIndex by rememberSaveable { mutableIntStateOf(0) }
    val tabNavScope = androidx.compose.runtime.rememberCoroutineScope()
    var pendingTabNavJob by remember { mutableStateOf<Job?>(null) }
    val activeTabRoute = when {
        currentRoute?.startsWith("coursedetails") == true -> Screen.Classes.route
        currentRoute == Screen.Help.route || currentRoute == Screen.About.route -> Screen.Settings.route
        else -> currentRoute
    }
    val currentTabIdx = navigationItems.indexOfFirst { it.route == activeTabRoute }
    SideEffect {
        if (currentTabIdx >= 0 && lastSelectedTabIndex != currentTabIdx) {
            lastSelectedTabIndex = currentTabIdx
        }
    }

    val backgroundGraphicsLayer = rememberGraphicsLayer()
    val rootBackdrop = rememberLayerBackdrop(graphicsLayer = backgroundGraphicsLayer)
    val wallpaperLiquidGlassBackdrop = rememberLiquidGlassLayer(graphicsLayer = backgroundGraphicsLayer)
    val baseWallpaperColor = if (ThemeState.isDark) Color(0xFF000000) else Color(0xFFF2F2F7)
    val baseWallpaperFallback = rememberLiquidCanvasSource(
        remember(baseWallpaperColor) { { drawRect(color = baseWallpaperColor) } }
    )
    val safeWallpaperLiquidGlassBackdrop = rememberLiquidMergedSource(
        baseWallpaperFallback,
        wallpaperLiquidGlassBackdrop
    )
    val screenLiquidGlassBackdrop = rememberLiquidGlassLayer()
    val combinedLiquidGlassBackdrop = rememberLiquidMergedSource(
        baseWallpaperFallback,
        wallpaperLiquidGlassBackdrop,
        screenLiquidGlassBackdrop
    )
    val scrimColorMutableState = remember { mutableStateOf(Color.Transparent) }
    val addMenuScrimBackdrop = remember(scrimColorMutableState) { DimScrimLiquidBackdrop(scrimColorMutableState) }
    val addMenuLiquidGlassBackdrop = rememberLiquidMergedSource(
        baseWallpaperFallback,
        wallpaperLiquidGlassBackdrop,
        screenLiquidGlassBackdrop,
        addMenuScrimBackdrop
    )
    val ownerView = androidx.compose.ui.platform.LocalView.current
    val liquidMenuHostState = remember(ownerView) {
        com.anish18.classflow.core.designsystem.glass.agsl.components.LiquidMenuHostState(ownerView)
    }
    val sheetPortalState = remember {
        com.anish18.classflow.core.designsystem.components.LiquidSheetPortalState()
    }
    val bgDensity = LocalDensity.current

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val layoutSpec = rememberClassFlowLayoutSpec(maxWidth, maxHeight)
        CompositionLocalProvider(
            LocalClassFlowLayoutSpec provides layoutSpec,
            LocalUndoManager provides undoManager,
            LocalBackdrop provides rootBackdrop,
            LocalLiquidGlassBackdrop provides safeWallpaperLiquidGlassBackdrop,
            com.anish18.classflow.core.designsystem.glass.agsl.components.LocalLiquidMenuHost provides liquidMenuHostState,
            com.anish18.classflow.core.designsystem.components.LocalLiquidSheetPortal provides sheetPortalState
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
            // Background mesh layer — recorded once without nested GraphicsLayer.record() calls
            // so wallpaperLiquidGlassBackdrop and rootBackdrop never drop pixels across transitions.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .onGloballyPositioned { coords ->
                        if (coords.isAttached) {
                            wallpaperLiquidGlassBackdrop.layerCoordinates = coords
                            rootBackdrop.layerCoordinates = coords
                        }
                    }
                    .drawWithContent {
                        val targetSize = IntSize(size.width.toInt(), size.height.toInt())
                        if (targetSize.width > 0 && targetSize.height > 0) {
                            backgroundGraphicsLayer.record(targetSize) {
                                val prevDensity = drawContext.density
                                drawContext.density = bgDensity
                                try {
                                    this@drawWithContent.drawContent()
                                } finally {
                                    drawContext.density = prevDensity
                                }
                            }
                            drawLayer(backgroundGraphicsLayer)
                            wallpaperLiquidGlassBackdrop.notifyContentRecorded()
                        } else {
                            drawContent()
                        }
                    }
            ) {
                BackgroundMesh()
            }

            // First-launch gate: show onboarding if not yet seen; skip legacy 7-step dialog tour.
            if (!hasSeenOnboarding) {
                OnboardingScreen(
                    appSettings = appSettings,
                    onFinished = {
                        appSettings.setHasSeenTutorial(true)
                    }
                )
            } else {
                Scaffold(
                    containerColor = Color.Transparent,
                    contentWindowInsets = WindowInsets(0, 0, 0, 0)
                ) { innerPadding ->
                    val showBottomBar = currentRoute in tabRoutes
                    val rootRecess = ThemeState.recessProgressAbove(-1)
                    val rootDensity = LocalDensity.current
                    val rootStatusBarPx = with(rootDensity) { WindowInsets.statusBars.asPaddingValues().calculateTopPadding().toPx() }
                    val rootScale = androidx.compose.ui.util.lerp(1f, 0.925f, rootRecess)
                    val rootCorner = (28f * rootRecess).dp
                    val rootTopShiftPx = (rootStatusBarPx + with(rootDensity) { 2.dp.toPx() }) * rootRecess

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .graphicsLayer {
                                if (rootRecess > 0.002f) {
                                    scaleX = rootScale
                                    scaleY = rootScale
                                    translationY = rootTopShiftPx
                                    transformOrigin = TransformOrigin(0.5f, 0f)
                                    shape = RoundedCornerShape(rootCorner)
                                    clip = true
                                }
                            }
                    ) {
                        // Main screen content container with haze for blur effects
                        val screenContentModifier = Modifier
                            .fillMaxSize()
                            .liquidGlassLayer(screenLiquidGlassBackdrop)
                        Box(
                            modifier = screenContentModifier
                        ) {
                            val getTabRank = remember {
                            { route: String? ->
                                val idx = tabRoutes.indexOf(route)
                                if (idx >= 0) idx else -1
                            }
                        }

                            val pushEnterEasing = remember { androidx.compose.animation.core.CubicBezierEasing(0.25f, 0.1f, 0.25f, 1.0f) }
                            val pushExitEasing = remember { androidx.compose.animation.core.CubicBezierEasing(0.4f, 0.0f, 0.2f, 1.0f) }
                            val pushSpring = remember { spring<IntOffset>(dampingRatio = 0.86f, stiffness = 340f) }
                            val pushEnter: androidx.compose.animation.AnimatedContentTransitionScope<androidx.navigation.NavBackStackEntry>.() -> androidx.compose.animation.EnterTransition = {
                                slideInHorizontally(initialOffsetX = { (it * 0.40f).toInt() }, animationSpec = pushSpring) +
                                    fadeIn(animationSpec = tween(280, easing = pushEnterEasing))
                            }
                            val pushExit: androidx.compose.animation.AnimatedContentTransitionScope<androidx.navigation.NavBackStackEntry>.() -> androidx.compose.animation.ExitTransition = {
                                slideOutHorizontally(targetOffsetX = { (-it * 0.12f).toInt() }, animationSpec = pushSpring) +
                                    fadeOut(animationSpec = tween(260, easing = pushExitEasing))
                            }
                            val pushPopEnter: androidx.compose.animation.AnimatedContentTransitionScope<androidx.navigation.NavBackStackEntry>.() -> androidx.compose.animation.EnterTransition = {
                                slideInHorizontally(initialOffsetX = { (-it * 0.12f).toInt() }, animationSpec = pushSpring) +
                                    fadeIn(animationSpec = tween(260, easing = pushEnterEasing))
                            }
                            val pushPopExit: androidx.compose.animation.AnimatedContentTransitionScope<androidx.navigation.NavBackStackEntry>.() -> androidx.compose.animation.ExitTransition = {
                                slideOutHorizontally(targetOffsetX = { (it * 0.40f).toInt() }, animationSpec = pushSpring) +
                                    fadeOut(animationSpec = tween(260, easing = pushExitEasing))
                            }

                            NavHost(
                                navController = navController,
                                startDestination = Screen.Home.route,
                                modifier = Modifier.fillMaxSize(),
                                enterTransition = {
                                    val initialRank = getTabRank(initialState.destination.route)
                                    val targetRank = getTabRank(targetState.destination.route)
                                    if (initialRank >= 0 && targetRank >= 0) {
                                        fadeIn(tween(110, easing = androidx.compose.animation.core.LinearOutSlowInEasing))
                                    } else {
                                        androidx.compose.animation.scaleIn(
                                            initialScale = 0.94f,
                                            transformOrigin = TransformOrigin.Center,
                                            animationSpec = spring(dampingRatio = 0.88f, stiffness = 280f)
                                        ) + fadeIn(animationSpec = tween(260, easing = androidx.compose.animation.core.CubicBezierEasing(0.25f, 0.1f, 0.25f, 1.0f))) +
                                        androidx.compose.animation.slideInVertically(
                                            initialOffsetY = { (it * 0.03f).toInt() },
                                            animationSpec = spring(dampingRatio = 0.88f, stiffness = 280f)
                                        )
                                    }
                                },
                                exitTransition = {
                                    val initialRank = getTabRank(initialState.destination.route)
                                    val targetRank = getTabRank(targetState.destination.route)
                                    if (initialRank >= 0 && targetRank >= 0) {
                                        fadeOut(tween(90, easing = androidx.compose.animation.core.FastOutLinearInEasing))
                                    } else {
                                        androidx.compose.animation.scaleOut(
                                            targetScale = 0.96f,
                                            transformOrigin = TransformOrigin.Center,
                                            animationSpec = spring(dampingRatio = 0.88f, stiffness = 280f)
                                        ) + fadeOut(animationSpec = tween(200, easing = androidx.compose.animation.core.CubicBezierEasing(0.4f, 0.0f, 0.2f, 1.0f)))
                                    }
                                },
                                popEnterTransition = {
                                    androidx.compose.animation.scaleIn(
                                        initialScale = 0.96f,
                                        transformOrigin = TransformOrigin.Center,
                                        animationSpec = spring(dampingRatio = 0.88f, stiffness = 280f)
                                    ) + fadeIn(animationSpec = tween(240, easing = androidx.compose.animation.core.CubicBezierEasing(0.25f, 0.1f, 0.25f, 1.0f)))
                                },
                                popExitTransition = {
                                    androidx.compose.animation.scaleOut(
                                        targetScale = 0.94f,
                                        transformOrigin = TransformOrigin.Center,
                                        animationSpec = spring(dampingRatio = 0.88f, stiffness = 280f)
                                    ) + fadeOut(animationSpec = tween(200, easing = androidx.compose.animation.core.CubicBezierEasing(0.4f, 0.0f, 0.2f, 1.0f))) +
                                    androidx.compose.animation.slideOutVertically(
                                        targetOffsetY = { (it * 0.03f).toInt() },
                                        animationSpec = spring(dampingRatio = 0.88f, stiffness = 280f)
                                    )
                                }
                            ) {
                                composable(Screen.Home.route) {
                                    HomeScreen(
                                        onOpenFlowAi = { showFlowAiSheet = true },
                                        onCourseClick = { courseId ->
                                            isAddMenuOpen = false
                                            activeCourseDetailId = courseId
                                        }
                                    )
                                }
                                composable(Screen.WeekView.route) {
                                    ScheduleScreen(
                                        onCourseClick = { courseId ->
                                            isAddMenuOpen = false
                                            activeCourseDetailId = courseId
                                        }
                                    )
                                }
                                composable(Screen.Classes.route) {
                                    CoursesScreen(
                                        onCourseClick = { courseId ->
                                            isAddMenuOpen = false
                                            activeCourseDetailId = courseId
                                        }
                                    )
                                }
                                composable(Screen.Settings.route) {
                                    SettingsScreen(
                                        onNavigateToHelp = {
                                            isSettingsSearchOpen = false
                                            settingsSearchQuery = ""
                                            navController.navigate(Screen.Help.route)
                                        },
                                        onNavigateToAbout = {
                                            isSettingsSearchOpen = false
                                            settingsSearchQuery = ""
                                            navController.navigate(Screen.About.route)
                                        },
                                        onOpenFlowAi = {
                                            isSettingsSearchOpen = false
                                            settingsSearchQuery = ""
                                            showFlowAiSheet = true
                                        },
                                        onStartTutorial = {},
                                        searchQuery = settingsSearchQuery,
                                        onSearchResultSelected = {
                                            isSettingsSearchOpen = false
                                            settingsSearchQuery = ""
                                        }
                                    )
                                }
                                composable(
                                    route = Screen.Tasks.route
                                ) {
                                    LaunchedEffect(Unit) {
                                        navController.navigate(Screen.Home.route) {
                                            popUpTo(navController.graph.findStartDestination().id) {
                                                saveState = true
                                            }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    }
                                }
                                composable(
                                    route = Screen.CourseDetails.route,
                                    arguments = listOf(navArgument("courseId") { type = NavType.StringType }),
                                    enterTransition = pushEnter,
                                    exitTransition = pushExit,
                                    popEnterTransition = pushPopEnter,
                                    popExitTransition = pushPopExit
                                ) {
                                    CourseDetailScreen(
                                        onBack = { navController.popBackStack() }
                                    )
                                }
                                composable(
                                    route = Screen.Help.route,
                                    enterTransition = pushEnter,
                                    exitTransition = pushExit,
                                    popEnterTransition = pushPopEnter,
                                    popExitTransition = pushPopExit
                                ) {
                                    HelpScreen(
                                        onBack = { navController.popBackStack() },
                                        onStartTutorial = {
                                            navController.popBackStack()
                                        }
                                    )
                                }
                                composable(
                                    route = Screen.About.route,
                                    enterTransition = pushEnter,
                                    exitTransition = pushExit,
                                    popEnterTransition = pushPopEnter,
                                    popExitTransition = pushPopExit
                                ) {
                                    AboutScreen(
                                        onBack = { navController.popBackStack() }
                                    )
                                }
                            }
                        }

                        CompositionLocalProvider(
                            LocalBackdrop provides rootBackdrop,
                            LocalLiquidGlassBackdrop provides combinedLiquidGlassBackdrop
                        ) {
                            val selectedIndex = lastSelectedTabIndex
                            val isSettingsTab = currentRoute == Screen.Settings.route
                            val isAddMenuShowing = showBottomBar && !isSettingsTab && isAddMenuOpen && !isAnyDialogOpen
                            val tabBarHoldProgress = remember { mutableFloatStateOf(0f) }
                            val tabBarActiveFraction = remember { mutableFloatStateOf(selectedIndex / 3f) }
                            val unionLayer = rememberLiquidGlassLayer()
                            val menuOrSearchOpen = isAddMenuOpen || (isSettingsTab && isSettingsSearchOpen)
                            val unionBlendAlpha: () -> Float = {
                                if (menuOrSearchOpen) 0f
                                else {
                                    val p = tabBarHoldProgress.floatValue.coerceIn(0f, 1f)
                                    val t = ((p - 0.02f) / 0.14f).coerceIn(0f, 1f)
                                    t * t * (3f - 2f * t)
                                }
                            }
                            SideEffect { scrimColorMutableState.value = Color.Transparent }

                            // iOS 27.2 seamless fused bar+orb glass silhouette during hold/drag (zIndex 109)
                            AnimatedVisibility(
                                visible = showBottomBar && !menuOrSearchOpen,
                                enter = fadeIn(animationSpec = tween(120)),
                                exit = fadeOut(animationSpec = tween(80)),
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .zIndex(109f)
                                    .fillMaxWidth()
                            ) {
                                Box(
                                    modifier = Modifier.fillMaxWidth(),
                                    contentAlignment = Alignment.BottomCenter
                                ) {
                                    BarOrbUnionChrome(
                                        backdrop = combinedLiquidGlassBackdrop,
                                        unionLayer = unionLayer,
                                        pressProgress = { if (menuOrSearchOpen) 0f else tabBarHoldProgress.floatValue },
                                        orbSize = layoutSpec.actionOrbSize,
                                        gap = layoutSpec.bottomBarSpacing,
                                        isLightTheme = !ThemeState.isDark,
                                        activeTabFraction = { tabBarActiveFraction.floatValue },
                                        modifier = Modifier
                                            .responsiveMaxWidth(layoutSpec.bottomBarMaxWidth)
                                            .navigationBarsPadding()
                                            .padding(
                                                start = (layoutSpec.horizontalPadding - 14.dp).coerceAtLeast(0.dp),
                                                end = (layoutSpec.horizontalPadding - 8.dp).coerceAtLeast(0.dp),
                                                bottom = (layoutSpec.bottomBarBottomPadding - 6.dp).coerceAtLeast(0.dp)
                                            )
                                            .height(74.dp)
                                    )
                                }
                            }

                            // iOS-style Liquid Glass bottom navigation bar (no dim scrim behind Quick Add)
                            AnimatedVisibility(
                                visible = showBottomBar,
                                enter = fadeIn(animationSpec = tween(180)) + slideInVertically(
                                    initialOffsetY = { it },
                                    animationSpec = spring(dampingRatio = 0.88f, stiffness = 380f)
                                ),
                                exit = fadeOut(animationSpec = tween(120)) + slideOutVertically(
                                    targetOffsetY = { it },
                                    animationSpec = spring(dampingRatio = 0.88f, stiffness = 380f)
                                ),
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .zIndex(110f)
                                    .fillMaxWidth()
                            ) {
                                Box(
                                    modifier = Modifier.fillMaxWidth(),
                                    contentAlignment = Alignment.BottomCenter
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .responsiveMaxWidth(layoutSpec.bottomBarMaxWidth)
                                            .navigationBarsPadding()
                                            .padding(
                                                start = layoutSpec.horizontalPadding,
                                                end = layoutSpec.horizontalPadding,
                                                bottom = layoutSpec.bottomBarBottomPadding
                                            ),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(layoutSpec.bottomBarSpacing)
                                    ) {
                                        AppBottomBar(
                                            selectedIndex = selectedIndex,
                                            onItemSelected = { index ->
                                                isAddMenuOpen = false
                                                isSettingsSearchOpen = false
                                                settingsSearchQuery = ""
                                                val screen = navigationItems[index]
                                                pendingTabNavJob?.cancel()
                                                val tabDistance = kotlin.math.abs(index - lastSelectedTabIndex)
                                                // Switch destination right as the droplet approaches landing so
                                                // lift + glide run uninterrupted at 60/120fps without mid-flight stalls.
                                                val navDelayMs = if (tabDistance > 1) 240L else 190L
                                                pendingTabNavJob = tabNavScope.launch {
                                                    delay(navDelayMs)
                                                    navController.navigate(screen.route) {
                                                        popUpTo(navController.graph.findStartDestination().id) {
                                                            saveState = true
                                                        }
                                                        launchSingleTop = true
                                                        restoreState = true
                                                    }
                                                }
                                            },
                                            backdrop = rootBackdrop,
                                            liquidBackdrop = combinedLiquidGlassBackdrop,
                                            onPressProgressChanged = { tabBarHoldProgress.floatValue = it },
                                            onActiveTabFractionChanged = { tabBarActiveFraction.floatValue = it },
                                            hideBaseChromeForUnion = unionBlendAlpha,
                                            unionBackgroundSource = if (!menuOrSearchOpen) unionLayer else null,
                                            modifier = Modifier.weight(1f)
                                        )

                                        // Slot reserved for the persistent Liquid Glass Add/Search Action Orb
                                        Spacer(modifier = Modifier.size(layoutSpec.actionOrbSize))
                                    }
                                }
                            }

                            // Transparent outside-tap dismiss hit area (no dimming backdrop).
                            if (isAddMenuShowing) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .zIndex(115f)
                                        .pointerInput(Unit) {
                                            detectTapGestures(onTap = { isAddMenuOpen = false })
                                        }
                                )
                            }

                            // Persistent Liquid Glass Add/Search Action Orb & stacked stacked glass pill menu
                            AnimatedVisibility(
                                visible = showBottomBar,
                                enter = fadeIn(animationSpec = tween(180)) + slideInVertically(
                                    initialOffsetY = { it },
                                    animationSpec = spring(dampingRatio = 0.88f, stiffness = 380f)
                                ),
                                exit = fadeOut(animationSpec = tween(120)) + slideOutVertically(
                                    targetOffsetY = { it },
                                    animationSpec = spring(dampingRatio = 0.88f, stiffness = 380f)
                                ),
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .zIndex(120f)
                                    .fillMaxWidth()
                            ) {
                                Box(
                                    modifier = Modifier.fillMaxWidth(),
                                    contentAlignment = Alignment.BottomCenter
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .responsiveMaxWidth(layoutSpec.bottomBarMaxWidth)
                                            .navigationBarsPadding(),
                                        contentAlignment = Alignment.BottomEnd
                                    ) {
                                        LiquidSearchMenu(
                                            isOpen = isSettingsTab && isSettingsSearchOpen,
                                            onToggleOpen = {
                                                isSettingsSearchOpen = !isSettingsSearchOpen
                                                if (!isSettingsSearchOpen) {
                                                    settingsSearchQuery = ""
                                                }
                                            },
                                            onDismiss = {
                                                isSettingsSearchOpen = false
                                                settingsSearchQuery = ""
                                            },
                                            query = settingsSearchQuery,
                                            onQueryChange = { settingsSearchQuery = it },
                                            backdrop = rootBackdrop,
                                            liquidBackdrop = combinedLiquidGlassBackdrop,
                                            buttonSize = layoutSpec.actionOrbSize,
                                            showButton = false,
                                            modifier = Modifier.fillMaxWidth()
                                        )

                                        MorphingAddActionMenu(
                                            isOpen = !isSettingsTab && isAddMenuOpen && !isAnyDialogOpen,
                                            onToggleOpen = {
                                                if (!isAnyDialogOpen) {
                                                    isAddMenuOpen = !isAddMenuOpen
                                                }
                                            },
                                            onDismiss = { isAddMenuOpen = false },
                                            onAddClass = {
                                                isAddMenuOpen = false
                                                showAddClassDialog = true
                                            },
                                            onAddCourse = {
                                                isAddMenuOpen = false
                                                showAddCourseDialog = true
                                            },
                                            onAddExam = {
                                                isAddMenuOpen = false
                                                showAddExamDialog = true
                                            },
                                            onAddTask = {
                                                isAddMenuOpen = false
                                                showAddTaskDialog = true
                                            },
                                            onAddHoliday = {
                                                isAddMenuOpen = false
                                                showAddHolidayDialog = true
                                            },
                                            onAddSemester = {
                                                isAddMenuOpen = false
                                                showAddSemesterDialog = true
                                            },
                                            buttonSize = layoutSpec.actionOrbSize,
                                            showButton = false,
                                            anchorBounds = addActionAnchorBounds,
                                            backdrop = rootBackdrop,
                                            liquidBackdrop = addMenuLiquidGlassBackdrop,
                                            modifier = Modifier.fillMaxWidth()
                                        )

                                        LiquidFloatingActionOrb(
                                            onClick = {
                                                if (isSettingsTab) {
                                                    isSettingsSearchOpen = !isSettingsSearchOpen
                                                    if (!isSettingsSearchOpen) {
                                                        settingsSearchQuery = ""
                                                    }
                                                } else if (!isAnyDialogOpen) {
                                                    isAddMenuOpen = !isAddMenuOpen
                                                }
                                            },
                                            contentDescription = when {
                                                isSettingsTab && isSettingsSearchOpen -> "Close Search"
                                                isSettingsTab -> "Open Search"
                                                isAddMenuOpen -> "Close menu"
                                                else -> "Add item"
                                            },
                                            buttonSize = layoutSpec.actionOrbSize,
                                            backdrop = rootBackdrop,
                                            liquidBackdrop = addMenuLiquidGlassBackdrop,
                                            onButtonPositioned = { bounds ->
                                                addActionAnchorBounds = bounds
                                            },
                                            pulseKey = isSettingsTab to (if (isSettingsTab) isSettingsSearchOpen else isAddMenuOpen),
                                            chromeAlpha = { 1f - unionBlendAlpha() },
                                            modifier = Modifier.padding(
                                                end = layoutSpec.horizontalPadding,
                                                bottom = layoutSpec.bottomBarBottomPadding
                                            )
                                        ) {
                                            MorphingActionOrbIcon(
                                                isSearchMode = isSettingsTab,
                                                isCloseMode = if (isSettingsTab) isSettingsSearchOpen else isAddMenuOpen,
                                                tint = if (ThemeState.isDark) Color(0xFFFFFFFF) else Color(0xFF000000)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // ── Course Details Sheet (ClassFlow PageSheet with stacked sub-sheets) ──
                    CompositionLocalProvider(
                        LocalBackdrop provides rootBackdrop,
                        LocalLiquidGlassBackdrop provides combinedLiquidGlassBackdrop
                    ) {
                        var lastCourseDetailId by rememberSaveable { mutableStateOf<String?>(null) }
                        val currentCourseId = activeCourseDetailId
                        SideEffect {
                            if (currentCourseId != null && lastCourseDetailId != currentCourseId) {
                                lastCourseDetailId = currentCourseId
                            }
                        }
                        LiquidDialog(
                            visible = activeCourseDetailId != null,
                            onDismissRequest = { activeCourseDetailId = null },
                            backdrop = rootBackdrop,
                            liquidBackdrop = combinedLiquidGlassBackdrop,
                            containerColor = DarkBackground,
                            solidContainer = true,
                            cornerRadius = 32.dp,
                            dialogHeight = 9999.dp,
                            topGap = 10.dp,
                            avoidNavBar = false,
                            showDragHandle = true
                        ) {
                            val targetId = currentCourseId ?: lastCourseDetailId
                            val dismissCourseSheet = com.anish18.classflow.core.designsystem.components.LocalLiquidDialogDismiss.current
                            if (targetId != null) {
                                CourseDetailScreen(
                                    courseIdOverride = targetId,
                                    isModalSheet = true,
                                    onBack = dismissCourseSheet
                                )
                            }
                        }
                    }

                    // ── Flow AI Chat Sheet ──────────────────────────────────────────────────
                    CompositionLocalProvider(
                        LocalBackdrop provides rootBackdrop,
                        LocalLiquidGlassBackdrop provides combinedLiquidGlassBackdrop
                    ) {
                        LiquidDialog(
                            visible = showFlowAiSheet,
                            onDismissRequest = { showFlowAiSheet = false },
                            backdrop = rootBackdrop,
                            liquidBackdrop = combinedLiquidGlassBackdrop,
                            containerColor = DarkBackground,
                            solidContainer = true,
                            cornerRadius = 32.dp,
                            dialogHeight = 9999.dp,
                            topGap = 10.dp,
                            avoidNavBar = false,
                            showDragHandle = true
                        ) {
                            val dismissFlowAiSheet = com.anish18.classflow.core.designsystem.components.LocalLiquidDialogDismiss.current
                            FlowAiScreen(
                                onClose = dismissFlowAiSheet,
                                onNavigateToTab = { tab ->
                                    val targetRoute = when (tab.lowercase()) {
                                        "week", "schedule" -> Screen.WeekView.route
                                        "classes", "courses" -> Screen.Classes.route
                                        "settings" -> Screen.Settings.route
                                        else -> Screen.Home.route
                                    }
                                    dismissFlowAiSheet()
                                    navController.navigate(targetRoute) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                            )
                        }
                    }

                    // ── Creation LiquidDialogs (rendered in front of receded parent card) ──

                    CompositionLocalProvider(
                        LocalBackdrop provides rootBackdrop,
                        LocalLiquidGlassBackdrop provides combinedLiquidGlassBackdrop
                    ) {
                        AddClassLiquidDialog(
                            visible = showAddClassDialog,
                            courses = courses,
                            existingClasses = classes,
                            anchorBounds = addActionAnchorBounds,
                            onDismissRequest = {
                                showAddClassDialog = false
                            },
                            onAddClass = { courseId, dayOfWeek, startTime, endTime, room, repeatMode, extraDate ->
                                mainViewModel.addClassSession(courseId, dayOfWeek, startTime, endTime, room, repeatMode, extraDate)
                            },
                            onSaveClassSession = { courseId, dayOfWeek, startTime, endTime, room, repeatMode, extraDate, block, floor ->
                                mainViewModel.addClassSession(courseId, dayOfWeek, startTime, endTime, room, repeatMode, extraDate, block, floor)
                            },
                            onCreateCourseAndClass = { cName, cCode, prof, colorHex, dayOfWeek, startTime, endTime, room, repeatMode, extraDate, block, floor ->
                                mainViewModel.addCourseAndClassSession(cName, cCode, prof, colorHex, dayOfWeek, startTime, endTime, room, repeatMode, extraDate, block, floor)
                            }
                        )

                        AddCourseLiquidDialog(
                            visible = showAddCourseDialog,
                            existingCourses = courses,
                            anchorBounds = addActionAnchorBounds,
                            onDismissRequest = {
                                showAddCourseDialog = false
                            },
                            onAddCourse = { name, shortName, professor, credits, room, colorHex ->
                                mainViewModel.addCourse(name, shortName, professor, credits, room, colorHex)
                            },
                            onSaveCourse = { name, shortName, professor, credits, room, colorHex, email, phone, syllabusUrl, notes ->
                                mainViewModel.addCourse(name, shortName, professor, credits, room, colorHex, email, phone, syllabusUrl, notes)
                            }
                        )

                        AddExamLiquidDialog(
                            visible = showAddExamDialog,
                            courses = courses,
                            anchorBounds = addActionAnchorBounds,
                            onDismissRequest = { showAddExamDialog = false },
                            onAddExam = { title, examType, courseId, examDate, examTime, location, notes, reminderMinutesBefore ->
                                mainViewModel.addExam(title, examType, courseId, examDate, examTime, location, notes, reminderMinutesBefore)
                            }
                        )

                        AddTaskLiquidDialog(
                            visible = showAddTaskDialog,
                            courses = courses,
                            anchorBounds = addActionAnchorBounds,
                            onDismissRequest = { showAddTaskDialog = false },
                            onAddTask = { title, desc, courseId, dueDate, dueTime ->
                                mainViewModel.addTask(title, desc, courseId, dueDate, dueTime)
                            },
                            onSubmitTaskWithPriority = { title, desc, courseId, dueDate, dueTime, priority ->
                                mainViewModel.addTask(title, desc, courseId, dueDate, dueTime, priority)
                            }
                        )

                        AddHolidayLiquidDialog(
                            visible = showAddHolidayDialog,
                            holidays = holidays,
                            anchorBounds = addActionAnchorBounds,
                            onDismissRequest = { showAddHolidayDialog = false },
                            onAddHoliday = { date, reason, isAcademic ->
                                mainViewModel.addHoliday(date, reason, isAcademic)
                            },
                            onUpdateHoliday = { holiday ->
                                mainViewModel.updateHoliday(holiday)
                            },
                            onRemoveHoliday = { holiday ->
                                mainViewModel.removeHoliday(holiday)
                            }
                        )

                        if (showAddSemesterDialog) {
                            AddSemesterLiquidDialog(
                                visible = true,
                                onDismissRequest = { showAddSemesterDialog = false },
                                onCreateSemester = { name, startDate, endDate ->
                                    mainViewModel.addSemester(name, startDate, endDate)
                                },
                                onSaveSemester = { name, startDate, endDate, isActive ->
                                    mainViewModel.addSemester(name, startDate, endDate, isActive)
                                }
                            )
                        }

                        // In-window Liquid Glass Menu overlay (above screens & bottom bar so live backdrop refraction works)
                        CompositionLocalProvider(
                            LocalBackdrop provides rootBackdrop,
                            LocalLiquidGlassBackdrop provides combinedLiquidGlassBackdrop
                        ) {
                            com.anish18.classflow.core.designsystem.glass.agsl.components.LiquidMenuOverlayHost(
                                state = liquidMenuHostState,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .zIndex(450f)
                            )
                        }
                    }

                    // Nested stacked modal sheets (e.g., Add Task / Edit Course over Course Details)
                    com.anish18.classflow.core.designsystem.components.LiquidSheetPortalHost(
                        state = sheetPortalState,
                        modifier = Modifier
                            .fillMaxSize()
                            .zIndex(1050f)
                    )
                }
            }
        }
    }
    }
}

@Stable
private class DimScrimLiquidBackdrop(
    private val colorState: State<Color>
) : LiquidGlassBackdrop {
    override val isCoordinatesDependent: Boolean = false

    override fun readSamplingState() {
        colorState.value
    }

    override fun DrawScope.drawLiquidGlass(
        density: Density,
        coordinates: LayoutCoordinates?,
        layerBlock: (GraphicsLayerScope.() -> Unit)?
    ) {
        val c = colorState.value
        if (c.alpha > 0.001f) {
            drawRect(color = c)
        }
    }
}
