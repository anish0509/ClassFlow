package com.anish18.classflow

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.content.edit
import androidx.core.view.WindowCompat
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import dagger.hilt.android.AndroidEntryPoint
import com.anish18.classflow.core.alarm.AlarmScheduler
import com.anish18.classflow.core.data.repository.AppSettings
import com.anish18.classflow.core.data.repository.TimetableRepository
import com.anish18.classflow.core.designsystem.display.HighRefreshRate
import com.anish18.classflow.core.designsystem.theme.ThemeState
import com.anish18.classflow.core.designsystem.theme.UniTimetableTheme
import com.anish18.classflow.core.widgets.ClassesWidgetReceiver
import com.anish18.classflow.core.widgets.TasksWidgetReceiver
import com.anish18.classflow.features.navigation.MainScreen
import javax.inject.Inject
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var appSettings: AppSettings

    @Inject
    lateinit var repository: TimetableRepository

    @Inject
    lateinit var examRepository: com.anish18.classflow.core.data.repository.ExamRepository

    private val destinationFlow = kotlinx.coroutines.flow.MutableStateFlow<String?>(null)
    private var lastNotificationDateCheck: java.time.LocalDate? = null
    private val displayListener = object : android.hardware.display.DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) = Unit
        override fun onDisplayRemoved(displayId: Int) = Unit
        override fun onDisplayChanged(displayId: Int) {
            HighRefreshRate.apply(this@MainActivity, window)
        }
    }

    override fun onResume() {
        super.onResume()
        HighRefreshRate.apply(this, window)
        val today = java.time.LocalDate.now()
        val dayChanged = lastNotificationDateCheck != today
        lastNotificationDateCheck = today
        lifecycleScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            try {
                com.anish18.classflow.core.alarm.LiveClassNotificationUpdater.update(this@MainActivity)
                if (dayChanged) {
                    val activeSemester = repository.getActiveSemester()
                    val classes = repository.activeClassesFlow.first()
                    val courses = repository.activeCoursesFlow.first()
                    val holidays = repository.getAllHolidays()
                    val attendances = repository.getAllAttendance()
                    AlarmScheduler.rescheduleAllReminders(
                        this@MainActivity, classes, courses,
                        appSettings.notificationsEnabled.value, appSettings.classReminderBuffer.value,
                        activeSemester, attendances, holidays
                    )
                    AlarmScheduler.rescheduleAllTaskReminders(
                        this@MainActivity, repository.allTasksFlow.first(), courses,
                        appSettings.taskReminderEnabled.value, appSettings.taskReminderBuffer.value,
                        activeSemester
                    )
                    AlarmScheduler.rescheduleAllExamReminders(
                        this@MainActivity, examRepository.getAllExamsFlow().first(), courses,
                        appSettings.examReminderEnabled.value, activeSemester
                    )
                    AlarmScheduler.scheduleStudyModeAlarms(
                        this@MainActivity, classes, appSettings.studyModeEnabled.value,
                        activeSemester, holidays, attendances
                    )
                    AlarmScheduler.scheduleDailyDigest(
                        this@MainActivity, appSettings.dailyDigestEnabled.value,
                        appSettings.morningDigestTime.value, activeSemester
                    )
                    AlarmScheduler.scheduleLiveClassTriggers(
                        this@MainActivity, classes, appSettings.liveClassNotificationEnabled.value,
                        activeSemester, attendances, holidays
                    )
                }
            } catch (_: Exception) {
            }
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        destinationFlow.value = intent.getStringExtra("destination")
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            HighRefreshRate.apply(this, window)
        }
    }

    override fun onDestroy() {
        getSystemService(android.hardware.display.DisplayManager::class.java)
            ?.unregisterDisplayListener(displayListener)
        super.onDestroy()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        WindowCompat.setDecorFitsSystemWindows(window, false)
        super.onCreate(savedInstanceState)
        HighRefreshRate.apply(this, window)
        getSystemService(android.hardware.display.DisplayManager::class.java)
            ?.registerDisplayListener(displayListener, null)
        
        destinationFlow.value = intent?.getStringExtra("destination")

        // Request POST_NOTIFICATIONS permission once at first start on Android 13+ (API 33+)
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            val permission = android.Manifest.permission.POST_NOTIFICATIONS
            val prefs = getSharedPreferences("classflow_prefs", MODE_PRIVATE)
            val alreadyPrompted = prefs.getBoolean("notification_permission_prompted", false)
            if (!alreadyPrompted &&
                androidx.core.content.ContextCompat.checkSelfPermission(this, permission) != android.content.pm.PackageManager.PERMISSION_GRANTED
            ) {
                prefs.edit { putBoolean("notification_permission_prompted", true) }
                androidx.core.app.ActivityCompat.requestPermissions(this, arrayOf(permission), 101)
            }
        }

        // Trigger widget update broadcast on app launch
        sendBroadcast(android.content.Intent(this, ClassesWidgetReceiver::class.java).apply {
            action = android.appwidget.AppWidgetManager.ACTION_APPWIDGET_UPDATE
            val appWidgetManager = android.appwidget.AppWidgetManager.getInstance(this@MainActivity)
            val ids = appWidgetManager.getAppWidgetIds(android.content.ComponentName(this@MainActivity, ClassesWidgetReceiver::class.java))
            putExtra(android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
        })
        sendBroadcast(android.content.Intent(this, TasksWidgetReceiver::class.java).apply {
            action = android.appwidget.AppWidgetManager.ACTION_APPWIDGET_UPDATE
            val appWidgetManager = android.appwidget.AppWidgetManager.getInstance(this@MainActivity)
            val ids = appWidgetManager.getAppWidgetIds(android.content.ComponentName(this@MainActivity, TasksWidgetReceiver::class.java))
            putExtra(android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
        })

        setContent {
            val backgroundStyle by appSettings.backgroundStyle.collectAsState()
            val wallpaperType by appSettings.wallpaperType.collectAsState()
            val wallpaperColorHex by appSettings.wallpaperColorHex.collectAsState()
            val wallpaperGradientId by appSettings.wallpaperGradientId.collectAsState()
            val wallpaperImageUri by appSettings.wallpaperImageUri.collectAsState()
            val wallpaperDimLevel by appSettings.wallpaperDimLevel.collectAsState()
            val destination by destinationFlow.collectAsState()
            
            androidx.compose.runtime.LaunchedEffect(backgroundStyle, wallpaperType, wallpaperColorHex, wallpaperGradientId, wallpaperImageUri, wallpaperDimLevel) {
                ThemeState.isDark = (backgroundStyle == "Dark")
                ThemeState.wallpaperType = wallpaperType
                ThemeState.wallpaperColorHex = wallpaperColorHex
                ThemeState.wallpaperGradientId = wallpaperGradientId
                ThemeState.wallpaperImageUri = wallpaperImageUri
                ThemeState.wallpaperDimLevel = wallpaperDimLevel
            }
            
            UniTimetableTheme {
                @OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
                androidx.compose.runtime.CompositionLocalProvider(
                    androidx.compose.foundation.LocalOverscrollConfiguration provides null
                ) {
                    MainScreen(
                        backgroundStyle = backgroundStyle,
                        initialRoute = destination,
                        onRouteConsumed = { destinationFlow.value = null }
                    )
                }
            }
        }
    }
}
