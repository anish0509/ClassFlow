package com.anish18.classflow

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.anish18.classflow.core.data.repository.AppSettings
import com.anish18.classflow.core.data.repository.TimetableRepository
import com.anish18.classflow.features.navigation.MainScreen
import com.anish18.classflow.core.designsystem.theme.UniTimetableTheme
import com.anish18.classflow.core.designsystem.theme.ThemeState
import com.anish18.classflow.core.alarm.AlarmScheduler
import com.anish18.classflow.core.widgets.ClassesWidgetReceiver
import com.anish18.classflow.core.widgets.TasksWidgetReceiver
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject
import androidx.core.view.WindowCompat

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var appSettings: AppSettings

    @Inject
    lateinit var repository: TimetableRepository

    private val destinationFlow = kotlinx.coroutines.flow.MutableStateFlow<String?>(null)

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        destinationFlow.value = intent.getStringExtra("destination")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        window.navigationBarColor = android.graphics.Color.TRANSPARENT
        super.onCreate(savedInstanceState)
        
        destinationFlow.value = intent?.getStringExtra("destination")

        // Request POST_NOTIFICATIONS permission once at first start on Android 13+ (API 33+)
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            val permission = android.Manifest.permission.POST_NOTIFICATIONS
            val prefs = getSharedPreferences("classflow_prefs", MODE_PRIVATE)
            val alreadyPrompted = prefs.getBoolean("notification_permission_prompted", false)
            if (!alreadyPrompted &&
                androidx.core.content.ContextCompat.checkSelfPermission(this, permission) != android.content.pm.PackageManager.PERMISSION_GRANTED
            ) {
                prefs.edit().putBoolean("notification_permission_prompted", true).apply()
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
