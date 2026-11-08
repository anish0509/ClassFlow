package com.anish18.classflow.features.navigation

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import kotlinx.coroutines.launch
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.graphics.TransformOrigin
import kotlin.math.roundToInt
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.Velocity
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.navigation.NavType
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.anish18.classflow.core.data.repository.AppSettings
import com.anish18.classflow.core.designsystem.components.BackgroundMesh
import com.anish18.classflow.core.designsystem.components.LocalHazeState
import com.anish18.classflow.core.designsystem.components.LocalScreenHazeState
import com.anish18.classflow.core.designsystem.components.LocalTutorialController
import com.anish18.classflow.core.designsystem.components.TutorialController
import com.anish18.classflow.core.designsystem.components.TutorialOverlay
import com.anish18.classflow.features.navigation.Screen
import com.anish18.classflow.features.classes.MyClassesScreen
import com.anish18.classflow.features.coursedetails.CourseDetailsScreen
import com.anish18.classflow.features.help.HelpScreen
import com.anish18.classflow.features.home.HomeScreen
import com.anish18.classflow.features.about.AboutScreen
import com.anish18.classflow.features.onboarding.OnboardingScreen
import com.anish18.classflow.features.settings.SettingsScreen
import com.anish18.classflow.features.weekview.WeekViewScreen
import com.anish18.classflow.core.designsystem.theme.*
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.haze
import com.anish18.classflow.core.designsystem.components.LocalBackdrop
import com.anish18.classflow.core.designsystem.components.LocalLiquidGlassBackdrop
import com.anish18.classflow.core.designsystem.glass.backdrop.backdrops.layerBackdrop
import com.anish18.classflow.core.designsystem.glass.backdrop.backdrops.rememberCombinedBackdrop
import com.anish18.classflow.core.designsystem.glass.backdrop.backdrops.rememberLayerBackdrop
import com.anish18.classflow.core.designsystem.glass.agsl.sources.rememberLiquidGlassLayer
import com.anish18.classflow.core.designsystem.glass.agsl.sources.rememberLiquidMergedSource
import com.anish18.classflow.core.designsystem.glass.agsl.sources.liquidGlassLayer
import javax.inject.Inject
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.lifecycle.viewModelScope
import com.anish18.classflow.core.data.model.ClassSession
import com.anish18.classflow.core.data.model.Course
import com.anish18.classflow.core.data.model.Exam
import com.anish18.classflow.core.data.model.Holiday
import com.anish18.classflow.core.data.model.Semester
import com.anish18.classflow.core.data.model.Task
import com.anish18.classflow.core.data.repository.ExamRepository
import com.anish18.classflow.core.data.repository.TimetableRepository
import com.anish18.classflow.core.designsystem.components.AddSemesterLiquidDialog
import com.anish18.classflow.core.designsystem.components.MorphingAddActionMenu
import com.anish18.classflow.core.designsystem.components.LiquidSearchMenu
import com.anish18.classflow.core.data.model.Attendance
import com.anish18.classflow.core.designsystem.components.AppBottomBar
import com.anish18.classflow.core.designsystem.components.GlobalUndoManager
import com.anish18.classflow.core.designsystem.components.LocalUndoManager
import com.anish18.classflow.features.classes.AddClassLiquidDialog
import com.anish18.classflow.features.classes.AddCourseLiquidDialog
import com.anish18.classflow.features.holiday.AddHolidayLiquidDialog
import com.anish18.classflow.features.tasks.AddTaskLiquidDialog
import com.anish18.classflow.features.tasks.AddExamLiquidDialog
import com.anish18.classflow.features.assistant.FlowAiScreen
import com.anish18.classflow.core.designsystem.components.LiquidDialog
import dagger.hilt.android.qualifiers.ApplicationContext
import android.content.Context
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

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
    val courses: StateFlow<List<Course>> = repository.allCoursesFlow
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
            val semesterId = repository.getActiveSemester()?.id ?: return@launch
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
            val semesterId = repository.getActiveSemester()?.id ?: return@launch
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
            val semesterId = repository.getActiveSemester()?.id ?: return@launch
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

    fun addExam(title: String, examType: String, courseId: String?, examDate: String, examTime: String, location: String?, notes: String?) {
        viewModelScope.launch {
            val semesterId = repository.getActiveSemester()?.id ?: return@launch
            val exam = Exam(
                title = title.trim(),
                examType = examType,
                courseId = courseId,
                examDate = examDate,
                examTime = examTime,
                location = location?.trim()?.ifEmpty { null },
                notes = notes?.trim()?.ifEmpty { null },
                semesterId = semesterId,
                reminderMinutesBefore = 60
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
    initialRoute: String? = null,
    onRouteConsumed: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val mainViewModel: MainViewModel = hiltViewModel()
    val appSettings: AppSettings = mainViewModel.appSettings
    val undoManager: GlobalUndoManager = mainViewModel.undoManager
    val hasSeenOnboarding by appSettings.hasSeenOnboarding.collectAsState()

    // Tutorial controller — survives recompositions; lives at root level
    val tutorialController = remember { TutorialController() }

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    val courses by mainViewModel.courses.collectAsState()
    val classes by mainViewModel.classes.collectAsState()
    val holidays by mainViewModel.holidays.collectAsState()

    var isAddMenuOpen by remember { mutableStateOf(false) }
    var showAddClassDialog by remember { mutableStateOf(false) }
    var showAddCourseDialog by remember { mutableStateOf(false) }
    var showAddExamDialog by remember { mutableStateOf(false) }
    var showAddTaskDialog by remember { mutableStateOf(false) }
    var showAddHolidayDialog by remember { mutableStateOf(false) }
    var showAddSemesterDialog by remember { mutableStateOf(false) }
    var showFlowAiSheet by remember { mutableStateOf(false) }
    var addActionAnchorBounds by remember { mutableStateOf<Rect?>(null) }
    var settingsSearchQuery by remember { mutableStateOf("") }
    var isSettingsSearchOpen by remember { mutableStateOf(false) }

    // True while any creation dialog is visible — used to suppress the FAB so it
    // doesn't bleed through the dialog glass at the bottom of the screen.
    val isAnyDialogOpen = showAddClassDialog || showAddCourseDialog ||
            showAddExamDialog || showAddTaskDialog || showAddHolidayDialog ||
            showAddSemesterDialog || showFlowAiSheet || ThemeState.isDialogOpen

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
    val activeTabRoute = when {
        currentRoute?.startsWith("coursedetails") == true -> Screen.Classes.route
        currentRoute == Screen.Help.route || currentRoute == Screen.About.route -> Screen.Settings.route
        else -> currentRoute
    }
    val currentTabIdx = navigationItems.indexOfFirst { it.route == activeTabRoute }
    if (currentTabIdx >= 0) {
        lastSelectedTabIndex = currentTabIdx
    }

    val backgroundHazeState = remember { HazeState() }
    val hazeState = remember { HazeState() }
    val rootBackdrop = rememberLayerBackdrop()
    val wallpaperLiquidGlassBackdrop = rememberLiquidGlassLayer()
    val screenLiquidGlassBackdrop = rememberLiquidGlassLayer()
    val combinedLiquidGlassBackdrop = rememberLiquidMergedSource(wallpaperLiquidGlassBackdrop, screenLiquidGlassBackdrop)
    val ownerView = androidx.compose.ui.platform.LocalView.current
    val liquidMenuHostState = remember(ownerView) {
        com.anish18.classflow.core.designsystem.glass.agsl.components.LiquidMenuHostState(ownerView)
    }

    CompositionLocalProvider(
        LocalHazeState provides backgroundHazeState,
        LocalScreenHazeState provides hazeState,
        LocalTutorialController provides tutorialController,
        LocalUndoManager provides undoManager,
        LocalBackdrop provides rootBackdrop,
        LocalLiquidGlassBackdrop provides combinedLiquidGlassBackdrop,
        com.anish18.classflow.core.designsystem.glass.agsl.components.LocalLiquidMenuHost provides liquidMenuHostState
    ) {
        Box(modifier = modifier.fillMaxSize()) {
            // Background mesh layer — captured as the wallpaper glass backdrop
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .liquidGlassLayer(wallpaperLiquidGlassBackdrop)
                    .layerBackdrop(rootBackdrop)
                    .haze(backgroundHazeState)
            ) {
                BackgroundMesh()
            }

            // First-launch gate: show onboarding if not yet seen
            if (!hasSeenOnboarding) {
                OnboardingScreen(
                    appSettings = appSettings,
                    onFinished = {
                        // Immediately start the interactive tutorial after onboarding
                        tutorialController.start()
                    }
                )
            } else {
                Scaffold(
                    containerColor = Color.Transparent,
                    contentWindowInsets = WindowInsets(0, 0, 0, 0)
                ) { _ ->
                    val showBottomBar = (currentRoute in tabRoutes) && !isAnyDialogOpen

                    Box(modifier = Modifier.fillMaxSize()) {
                        // Main screen content container with haze for blur effects
                        val screenContentModifier = Modifier
                            .fillMaxSize()
                            .liquidGlassLayer(screenLiquidGlassBackdrop)
                            .haze(hazeState)
                        Box(
                            modifier = screenContentModifier
                        ) {
                            val getTabRank = remember {
                            { route: String? ->
                                val idx = tabRoutes.indexOf(route)
                                if (idx >= 0) idx else -1
                            }
                        }

                            NavHost(
                                navController = navController,
                                startDestination = Screen.Home.route,
                                modifier = Modifier.fillMaxSize(),
                                enterTransition = {
                                    val initialRank = getTabRank(initialState.destination.route)
                                    val targetRank = getTabRank(targetState.destination.route)
                                    if (initialRank >= 0 && targetRank >= 0) {
                                        if (targetRank > initialRank) {
                                            slideInHorizontally(initialOffsetX = { (it * 0.12f).toInt() }, animationSpec = spring(dampingRatio = 0.88f, stiffness = 280f)) + fadeIn(tween(260, easing = androidx.compose.animation.core.CubicBezierEasing(0.25f, 0.1f, 0.25f, 1.0f)))
                                        } else {
                                            slideInHorizontally(initialOffsetX = { (-it * 0.12f).toInt() }, animationSpec = spring(dampingRatio = 0.88f, stiffness = 280f)) + fadeIn(tween(260, easing = androidx.compose.animation.core.CubicBezierEasing(0.25f, 0.1f, 0.25f, 1.0f)))
                                        }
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
                                        if (targetRank > initialRank) {
                                            slideOutHorizontally(targetOffsetX = { (-it * 0.12f).toInt() }, animationSpec = spring(dampingRatio = 0.88f, stiffness = 280f)) + fadeOut(tween(200, easing = androidx.compose.animation.core.CubicBezierEasing(0.4f, 0.0f, 0.2f, 1.0f)))
                                        } else {
                                            slideOutHorizontally(targetOffsetX = { (it * 0.12f).toInt() }, animationSpec = spring(dampingRatio = 0.88f, stiffness = 280f)) + fadeOut(tween(200, easing = androidx.compose.animation.core.CubicBezierEasing(0.4f, 0.0f, 0.2f, 1.0f)))
                                        }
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
                                            navController.navigate("coursedetails/$courseId")
                                        }
                                    )
                                }
                                composable(Screen.WeekView.route) {
                                    WeekViewScreen(
                                        onCourseClick = { courseId ->
                                            navController.navigate("coursedetails/$courseId")
                                        }
                                    )
                                }
                                composable(Screen.Classes.route) {
                                    MyClassesScreen(
                                        onCourseClick = { courseId ->
                                            navController.navigate("coursedetails/$courseId")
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
                                        onStartTutorial = {
                                            tutorialController.start()
                                        },
                                        searchQuery = settingsSearchQuery,
                                        onSearchQueryChange = { settingsSearchQuery = it },
                                        onSearchResultSelected = {
                                            isSettingsSearchOpen = false
                                            settingsSearchQuery = ""
                                        }
                                    )
                                }
                                composable(
                                    route = Screen.CourseDetails.route,
                                    arguments = listOf(navArgument("courseId") { type = NavType.StringType }),
                                    enterTransition = {
                                        // iOS push: new screen slides in from the right
                                        slideInHorizontally(
                                            initialOffsetX = { (it * 0.40f).toInt() },
                                            animationSpec = spring(dampingRatio = 0.86f, stiffness = 340f)
                                        ) + fadeIn(animationSpec = tween(280, easing = androidx.compose.animation.core.CubicBezierEasing(0.25f, 0.1f, 0.25f, 1.0f)))
                                    },
                                    exitTransition = {
                                        // iOS push exit: underlying screen has subtle left parallax
                                        slideOutHorizontally(
                                            targetOffsetX = { (-it * 0.12f).toInt() },
                                            animationSpec = spring(dampingRatio = 0.86f, stiffness = 340f)
                                        ) + fadeOut(animationSpec = tween(260, easing = androidx.compose.animation.core.CubicBezierEasing(0.4f, 0.0f, 0.2f, 1.0f)))
                                    },
                                    popEnterTransition = {
                                        // iOS pop: underlying screen slides back from left parallax position
                                        slideInHorizontally(
                                            initialOffsetX = { (-it * 0.12f).toInt() },
                                            animationSpec = spring(dampingRatio = 0.86f, stiffness = 340f)
                                        ) + fadeIn(animationSpec = tween(260, easing = androidx.compose.animation.core.CubicBezierEasing(0.25f, 0.1f, 0.25f, 1.0f)))
                                    },
                                    popExitTransition = {
                                        // iOS pop exit: detail screen slides back off to the right
                                        slideOutHorizontally(
                                            targetOffsetX = { (it * 0.40f).toInt() },
                                            animationSpec = spring(dampingRatio = 0.86f, stiffness = 340f)
                                        ) + fadeOut(animationSpec = tween(260, easing = androidx.compose.animation.core.CubicBezierEasing(0.4f, 0.0f, 0.2f, 1.0f)))
                                    }
                                ) {
                                    CourseDetailsScreen(
                                        onBack = { navController.popBackStack() }
                                    )
                                }
                                composable(
                                    route = Screen.Help.route,
                                    enterTransition = {
                                        slideInHorizontally(
                                            initialOffsetX = { (it * 0.40f).toInt() },
                                            animationSpec = spring(dampingRatio = 0.86f, stiffness = 340f)
                                        ) + fadeIn(animationSpec = tween(280, easing = androidx.compose.animation.core.CubicBezierEasing(0.25f, 0.1f, 0.25f, 1.0f)))
                                    },
                                    exitTransition = {
                                        slideOutHorizontally(
                                            targetOffsetX = { (-it * 0.12f).toInt() },
                                            animationSpec = spring(dampingRatio = 0.86f, stiffness = 340f)
                                        ) + fadeOut(animationSpec = tween(260, easing = androidx.compose.animation.core.CubicBezierEasing(0.4f, 0.0f, 0.2f, 1.0f)))
                                    },
                                    popEnterTransition = {
                                        slideInHorizontally(
                                            initialOffsetX = { (-it * 0.12f).toInt() },
                                            animationSpec = spring(dampingRatio = 0.86f, stiffness = 340f)
                                        ) + fadeIn(animationSpec = tween(260, easing = androidx.compose.animation.core.CubicBezierEasing(0.25f, 0.1f, 0.25f, 1.0f)))
                                    },
                                    popExitTransition = {
                                        slideOutHorizontally(
                                            targetOffsetX = { (it * 0.40f).toInt() },
                                            animationSpec = spring(dampingRatio = 0.86f, stiffness = 340f)
                                        ) + fadeOut(animationSpec = tween(260, easing = androidx.compose.animation.core.CubicBezierEasing(0.4f, 0.0f, 0.2f, 1.0f)))
                                    }
                                ) {
                                    HelpScreen(
                                        onBack = { navController.popBackStack() },
                                        onStartTutorial = {
                                            navController.popBackStack()
                                            tutorialController.start()
                                        }
                                    )
                                }
                                composable(
                                    route = Screen.About.route,
                                    enterTransition = {
                                        slideInHorizontally(
                                            initialOffsetX = { (it * 0.40f).toInt() },
                                            animationSpec = spring(dampingRatio = 0.86f, stiffness = 340f)
                                        ) + fadeIn(animationSpec = tween(280, easing = androidx.compose.animation.core.CubicBezierEasing(0.25f, 0.1f, 0.25f, 1.0f)))
                                    },
                                    exitTransition = {
                                        slideOutHorizontally(
                                            targetOffsetX = { (-it * 0.12f).toInt() },
                                            animationSpec = spring(dampingRatio = 0.86f, stiffness = 340f)
                                        ) + fadeOut(animationSpec = tween(260, easing = androidx.compose.animation.core.CubicBezierEasing(0.4f, 0.0f, 0.2f, 1.0f)))
                                    },
                                    popEnterTransition = {
                                        slideInHorizontally(
                                            initialOffsetX = { (-it * 0.12f).toInt() },
                                            animationSpec = spring(dampingRatio = 0.86f, stiffness = 340f)
                                        ) + fadeIn(animationSpec = tween(260, easing = androidx.compose.animation.core.CubicBezierEasing(0.25f, 0.1f, 0.25f, 1.0f)))
                                    },
                                    popExitTransition = {
                                        slideOutHorizontally(
                                            targetOffsetX = { (it * 0.40f).toInt() },
                                            animationSpec = spring(dampingRatio = 0.86f, stiffness = 340f)
                                        ) + fadeOut(animationSpec = tween(260, easing = androidx.compose.animation.core.CubicBezierEasing(0.4f, 0.0f, 0.2f, 1.0f)))
                                    }
                                ) {
                                    AboutScreen(
                                        onBack = { navController.popBackStack() }
                                    )
                                }
                            }
                        }

                        // Tutorial overlay — rendered BELOW the nav bar so the glass pill
                        // always sits on top of the scrim and is never dimmed/blackened.
                        TutorialOverlay(
                            controller = tutorialController,
                            onDone = {
                                appSettings.setHasSeenTutorial(true)
                            }
                        )

                        CompositionLocalProvider(
                            LocalBackdrop provides rootBackdrop,
                            LocalLiquidGlassBackdrop provides combinedLiquidGlassBackdrop
                        ) {
                            // Outside-tap dismiss barrier with smooth dimmed scrim ONLY when Quick Add menu is open (matches iOS)
                            androidx.compose.animation.AnimatedVisibility(
                                visible = isAddMenuOpen,
                                enter = androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(200)),
                                exit = androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(150)),
                                modifier = Modifier
                                    .fillMaxSize()
                                    .zIndex(106f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(Color.Black.copy(alpha = 0.04f))
                                        .pointerInput(Unit) {
                                            detectTapGestures(onTap = {
                                                isAddMenuOpen = false
                                            })
                                        }
                                )
                            }

                            // iOS-style Liquid Glass bottom navigation bar + Morphing Add Action Menu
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
                                val selectedIndex = lastSelectedTabIndex
                                val isSettingsTab = currentRoute == Screen.Settings.route

                                Box(modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        modifier = Modifier
                                            .align(Alignment.BottomCenter)
                                            .fillMaxWidth()
                                            .navigationBarsPadding()
                                            .padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        AppBottomBar(
                                            selectedIndex = selectedIndex,
                                            onItemSelected = { index ->
                                                isAddMenuOpen = false
                                                isSettingsSearchOpen = false
                                                settingsSearchQuery = ""
                                                val screen = navigationItems[index]
                                                navController.navigate(screen.route) {
                                                    popUpTo(navController.graph.findStartDestination().id) {
                                                        saveState = true
                                                    }
                                                    launchSingleTop = true
                                                    restoreState = true
                                                }
                                            },
                                            backdrop = rootBackdrop,
                                            liquidBackdrop = combinedLiquidGlassBackdrop,
                                            modifier = Modifier.weight(1f)
                                        )

                                        // Slot reserved for the Morphing Add/Search Action Button
                                        Spacer(modifier = Modifier.size(60.dp))
                                    }

                                    AnimatedContent(
                                        targetState = isSettingsTab,
                                        transitionSpec = {
                                            (scaleIn(
                                                initialScale = 0.78f,
                                                animationSpec = spring(dampingRatio = 0.72f, stiffness = 460f)
                                            ) + fadeIn(animationSpec = tween(160))).togetherWith(
                                                scaleOut(
                                                    targetScale = 0.78f,
                                                    animationSpec = tween(120)
                                                ) + fadeOut(animationSpec = tween(110))
                                            )
                                        },
                                        label = "BottomActionOrbMorph",
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .align(Alignment.BottomCenter)
                                            .zIndex(108f)
                                            .navigationBarsPadding()
                                    ) { onSettings ->
                                        Box(
                                            modifier = Modifier.fillMaxWidth(),
                                            contentAlignment = Alignment.BottomEnd
                                        ) {
                                            if (onSettings) {
                                                // Liquid Glass Search Floating Action Button & Emergent Liquid Search Typebox
                                                LiquidSearchMenu(
                                                    isOpen = isSettingsSearchOpen,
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
                                                    modifier = Modifier.fillMaxWidth()
                                                )
                                            } else {
                                                // Custom Morphing Liquid Glass Action Menu & Button (Other Tabs):
                                                MorphingAddActionMenu(
                                                    isOpen = isAddMenuOpen && !isAnyDialogOpen,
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
                                                    onButtonPositioned = { bounds ->
                                                        addActionAnchorBounds = bounds
                                                    },
                                                    backdrop = rootBackdrop,
                                                    liquidBackdrop = combinedLiquidGlassBackdrop,
                                                    modifier = Modifier.fillMaxWidth()
                                                )
                                            }
                                        }
                                    }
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
                            cornerRadius = 28.dp,
                            dialogHeight = 9999.dp,
                            topGap = 6.dp,
                            avoidNavBar = true
                        ) {
                            FlowAiScreen(onClose = { showFlowAiSheet = false })
                        }
                    }

                    // ── Creation LiquidDialogs (rendered in front of receded parent card) ──

                    CompositionLocalProvider(
                        LocalBackdrop provides rootBackdrop,
                        LocalLiquidGlassBackdrop provides combinedLiquidGlassBackdrop
                    ) {
                        if (showAddClassDialog) {
                            AddClassLiquidDialog(
                                visible = true,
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
                        }

                        if (showAddCourseDialog) {
                            AddCourseLiquidDialog(
                                visible = true,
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
                        }

                        if (showAddExamDialog) {
                            AddExamLiquidDialog(
                                visible = true,
                                courses = courses,
                                anchorBounds = addActionAnchorBounds,
                                onDismissRequest = { showAddExamDialog = false },
                                onAddExam = { title, examType, courseId, examDate, examTime, location, notes ->
                                    mainViewModel.addExam(title, examType, courseId, examDate, examTime, location, notes)
                                }
                            )
                        }

                        if (showAddTaskDialog) {
                            AddTaskLiquidDialog(
                                visible = true,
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
                        }

                        if (showAddHolidayDialog) {
                            AddHolidayLiquidDialog(
                                visible = true,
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
                        }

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
                }
            }
        }
    }
}
}
