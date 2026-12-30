package com.anish18.classflow.features.settings

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anish18.classflow.R
import com.anish18.classflow.core.data.model.ClassSession
import com.anish18.classflow.core.data.model.Course
import com.anish18.classflow.core.data.model.Holiday
import com.anish18.classflow.core.data.model.Task
import com.anish18.classflow.core.data.model.isActiveOnDate
import com.anish18.classflow.core.designsystem.components.ClassesWidgetPreviewCard
import com.anish18.classflow.core.designsystem.components.LiquidToggle
import com.anish18.classflow.core.designsystem.components.TasksWidgetPreviewCard
import com.anish18.classflow.core.designsystem.components.rememberScrollEdgeProgress
import com.anish18.classflow.core.designsystem.components.toLiquidGlassBackdrop
import com.anish18.classflow.core.designsystem.components.triggerAllWidgetsRefresh
import com.anish18.classflow.core.designsystem.glass.agsl.components.LiquidSegmentedControl
import com.anish18.classflow.core.designsystem.glass.engine.Backdrop
import com.anish18.classflow.core.designsystem.glass.engine.backdrops.layerBackdrop
import com.anish18.classflow.core.designsystem.glass.engine.backdrops.rememberCombinedBackdrop
import com.anish18.classflow.core.designsystem.glass.engine.backdrops.rememberLayerBackdrop
import com.anish18.classflow.core.designsystem.theme.TextPrimary
import com.anish18.classflow.core.designsystem.theme.TextSecondary
import com.anish18.classflow.core.designsystem.theme.ThemeState
import com.anish18.classflow.core.widgets.ClassesWidgetReceiver
import com.anish18.classflow.core.widgets.TasksWidgetReceiver
import java.time.LocalDate
import kotlinx.coroutines.launch

@Composable
internal fun SettingsNotificationsSubPage(
    modifier: Modifier,
    isCurrentPage: Boolean,
    viewModel: SettingsViewModel,
    statusBarHeight: Dp,
    screenBackdrop: Backdrop,
    notificationsEnabled: Boolean,
    classReminderBuffer: Int,
    classBufferOptions: List<Pair<Int, String>>,
    taskReminderEnabled: Boolean,
    taskReminderBuffer: Int,
    taskBufferOptions: List<Pair<Int, String>>,
    examReminderEnabled: Boolean,
    liveClassNotificationEnabled: Boolean,
    requestNotificationPermissionIfFirstTime: () -> Unit,
    onBack: () -> Unit
) {
    val IosRed = SettingsIosColors.Red
    val IosOrange = SettingsIosColors.Orange
    val IosGreen = SettingsIosColors.Green
    val IosBlue = SettingsIosColors.Blue
    val IosTeal = SettingsIosColors.Teal
    val IosIndigo = SettingsIosColors.Indigo
    val IosGray = SettingsIosColors.Gray
    var showClassPickerSheet by remember { mutableStateOf(false) }
    var isClassPickerActive by remember { mutableStateOf(false) }
    var showTaskPickerSheet by remember { mutableStateOf(false) }
    var isTaskPickerActive by remember { mutableStateOf(false) }

    LaunchedEffect(isCurrentPage) {
        if (!isCurrentPage) {
            showClassPickerSheet = false
            isClassPickerActive = false
            showTaskPickerSheet = false
            isTaskPickerActive = false
        }
    }

    val currentClassLabel = remember(classReminderBuffer) {
        classBufferOptions.find { it.first == classReminderBuffer }?.second ?: "${classReminderBuffer}m before"
    }
    val currentTaskLabel = remember(taskReminderBuffer) {
        taskBufferOptions.find { it.first == taskReminderBuffer }?.second ?: "${taskReminderBuffer}m before"
    }
    val activeToggleColor = if (ThemeState.isDark) Color(0xFF0A84FF) else Color(0xFF007AFF)
    val menuOrange = if (ThemeState.isDark) Color(0xFFFF9F0A) else IosOrange
    val notificationsListState = rememberLazyListState()
    val notificationsEdgeProgress = rememberScrollEdgeProgress(notificationsListState)
    val notificationsContentBackdrop = rememberLayerBackdrop()
    val combinedNotificationsBackdrop = rememberCombinedBackdrop(screenBackdrop, notificationsContentBackdrop)
    val notificationsNeedsCapture = isCurrentPage && (
        notificationsEdgeProgress > 0.001f ||
            showClassPickerSheet || isClassPickerActive ||
            showTaskPickerSheet || isTaskPickerActive
        )

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = notificationsListState,
            modifier = modifier
                .fillMaxSize()
                .layerBackdrop(notificationsContentBackdrop, captureEnabled = notificationsNeedsCapture),
            contentPadding = PaddingValues(
                top = statusBarHeight + 58.dp,
                bottom = 130.dp,
                start = 16.dp,
                end = 16.dp
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Class Reminders
            item {
                SettingSectionHeader("Class Reminders")
                LiquidSettingSectionCard {
                    SettingItem(
                        iconRes = R.drawable.ic_settings_bell,
                        iconBgColor = IosRed,
                        title = "Class Notifications",
                        showChevron = false,
                        trailingContent = {
                            LiquidToggle(
                                checked = notificationsEnabled,
                                onCheckedChange = { enabled ->
                                    viewModel.setNotificationsEnabled(enabled)
                                    if (enabled) requestNotificationPermissionIfFirstTime()
                                },
                                backdrop = screenBackdrop,
                                activeColor = activeToggleColor
                            )
                        }
                    )
                    if (notificationsEnabled) {
                        IosSettingDivider()
                        NotificationTimePickerRow(
                            icon = Icons.Default.Schedule,
                            iconBgColor = IosBlue,
                            title = "Reminder Buffer",
                            currentValue = classReminderBuffer,
                            currentLabel = currentClassLabel,
                            options = classBufferOptions,
                            accentColor = activeToggleColor,
                            pillTint = IosBlue,
                            expanded = showClassPickerSheet,
                            originHidden = isClassPickerActive,
                            backdrop = combinedNotificationsBackdrop,
                            onExpandedChange = { showClassPickerSheet = it },
                            onOriginHiddenChange = { isClassPickerActive = it },
                            onSelect = { viewModel.setClassReminderBuffer(it) }
                        )
                    }
                    IosSettingDivider()
                    SettingItem(
                        icon = Icons.Default.Timer,
                        iconBgColor = IosGreen,
                        title = "Live Class Countdown",
                        showChevron = false,
                        trailingContent = {
                            LiquidToggle(
                                checked = liveClassNotificationEnabled,
                                onCheckedChange = { enabled ->
                                    viewModel.setLiveClassNotificationEnabled(enabled)
                                    if (enabled) requestNotificationPermissionIfFirstTime()
                                },
                                backdrop = screenBackdrop,
                                activeColor = activeToggleColor
                            )
                        }
                    )
                }
            }

            // 2. Tasks & Exams
            item {
                SettingSectionHeader("Tasks & Exams")
                LiquidSettingSectionCard {
                    SettingItem(
                        iconRes = R.drawable.ic_task,
                        iconBgColor = IosOrange,
                        title = "Task Deadlines",
                        showChevron = false,
                        trailingContent = {
                            LiquidToggle(
                                checked = taskReminderEnabled,
                                onCheckedChange = { enabled ->
                                    viewModel.setTaskReminderEnabled(enabled)
                                    if (enabled) requestNotificationPermissionIfFirstTime()
                                },
                                backdrop = screenBackdrop,
                                activeColor = activeToggleColor
                            )
                        }
                    )
                    if (taskReminderEnabled) {
                        IosSettingDivider()
                        NotificationTimePickerRow(
                            icon = Icons.Default.AccessTime,
                            iconBgColor = IosOrange,
                            title = "Task Lead Time",
                            currentValue = taskReminderBuffer,
                            currentLabel = currentTaskLabel,
                            options = taskBufferOptions,
                            accentColor = menuOrange,
                            pillTint = IosOrange,
                            expanded = showTaskPickerSheet,
                            originHidden = isTaskPickerActive,
                            backdrop = combinedNotificationsBackdrop,
                            onExpandedChange = { showTaskPickerSheet = it },
                            onOriginHiddenChange = { isTaskPickerActive = it },
                            onSelect = { viewModel.setTaskReminderBuffer(it) }
                        )
                    }
                    IosSettingDivider()
                    SettingItem(
                        icon = Icons.Default.Event,
                        iconBgColor = Color(0xFFFF375F),
                        title = "Exam Reminders",
                        showChevron = false,
                        trailingContent = {
                            LiquidToggle(
                                checked = examReminderEnabled,
                                onCheckedChange = { enabled ->
                                    viewModel.setExamReminderEnabled(enabled)
                                    if (enabled) requestNotificationPermissionIfFirstTime()
                                },
                                backdrop = screenBackdrop,
                                activeColor = activeToggleColor
                            )
                        }
                    )
                }
                SettingSectionFooter("Classes on holiday dates, cancelled classes, and shifted-away slots automatically skip reminders.")
            }
        }

        IosSubPageHeader(
            title = "Notifications",
            onBack = { onBack() },
            scrollEdgeProgress = notificationsEdgeProgress,
            backdrop = if (notificationsEdgeProgress > 0.001f) combinedNotificationsBackdrop else screenBackdrop
        )
    }
}

@Composable
internal fun SettingsAppearanceSubPage(
    modifier: Modifier,
    isCurrentPage: Boolean,
    viewModel: SettingsViewModel,
    statusBarHeight: Dp,
    screenBackdrop: Backdrop,
    onBack: () -> Unit
) {
    val IosRed = SettingsIosColors.Red
    val IosOrange = SettingsIosColors.Orange
    val IosGreen = SettingsIosColors.Green
    val IosBlue = SettingsIosColors.Blue
    val IosTeal = SettingsIosColors.Teal
    val IosIndigo = SettingsIosColors.Indigo
    val IosGray = SettingsIosColors.Gray
    val appearanceListState = rememberLazyListState()
    val appearanceEdgeProgress = rememberScrollEdgeProgress(appearanceListState)
    val appearanceContentBackdrop = rememberLayerBackdrop()
    val combinedAppearanceBackdrop = rememberCombinedBackdrop(screenBackdrop, appearanceContentBackdrop)
    val appearanceNeedsCapture = isCurrentPage && appearanceEdgeProgress > 0.001f
    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = appearanceListState,
            modifier = modifier
                .fillMaxSize()
                .layerBackdrop(appearanceContentBackdrop, captureEnabled = appearanceNeedsCapture),
            contentPadding = PaddingValues(
                top = statusBarHeight + 58.dp,
                bottom = 130.dp,
                start = 16.dp,
                end = 16.dp
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                SettingSectionHeader("Theme")
                LiquidSettingSectionCard {
                    AppearanceThemeSelector(
                        isDark = ThemeState.isDark,
                        onSelectDark = { isDark ->
                            ThemeState.isDark = isDark
                            viewModel.setBackgroundStyle(if (isDark) "Dark" else "Light")
                        }
                    )
                    IosSettingDivider()
                    SettingItem(
                        iconRes = if (ThemeState.isDark) R.drawable.ic_settings_moon else R.drawable.ic_settings_sun,
                        iconBgColor = IosIndigo,
                        title = "Dark Mode",
                        showChevron = false,
                        trailingContent = {
                            LiquidToggle(
                                checked = ThemeState.isDark,
                                onCheckedChange = { isDarkChecked ->
                                    ThemeState.isDark = isDarkChecked
                                    viewModel.setBackgroundStyle(if (isDarkChecked) "Dark" else "Light")
                                },
                                backdrop = screenBackdrop,
                                activeColor = if (ThemeState.isDark) Color(0xFF0A84FF) else Color(0xFF007AFF)
                            )
                        }
                    )
                }
            }
        }

        IosSubPageHeader(
            title = "Appearance",
            onBack = { onBack() },
            scrollEdgeProgress = appearanceEdgeProgress,
            backdrop = if (appearanceEdgeProgress > 0.001f) combinedAppearanceBackdrop else screenBackdrop
        )
    }
}

@Composable
internal fun SettingsWidgetsSubPage(
    modifier: Modifier,
    isCurrentPage: Boolean,
    statusBarHeight: Dp,
    screenBackdrop: Backdrop,
    classes: List<ClassSession>,
    courses: List<Course>,
    tasks: List<Task>,
    holidays: List<Holiday>,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val IosRed = SettingsIosColors.Red
    val IosOrange = SettingsIosColors.Orange
    val IosGreen = SettingsIosColors.Green
    val IosBlue = SettingsIosColors.Blue
    val IosTeal = SettingsIosColors.Teal
    val IosIndigo = SettingsIosColors.Indigo
    val IosGray = SettingsIosColors.Gray
    var classesPreviewCompact by remember { mutableStateOf(false) }
    var didRefreshWidgets by remember { mutableStateOf(false) }
    val todayClassCount = remember(classes) {
        val today = LocalDate.now()
        classes.count { it.isActiveOnDate(today) }
    }
    val pendingTaskCount = remember(tasks) {
        tasks.count { !it.status.equals("completed", ignoreCase = true) }
    }

    LaunchedEffect(didRefreshWidgets) {
        if (didRefreshWidgets) {
            kotlinx.coroutines.delay(2000)
            didRefreshWidgets = false
        }
    }

    val widgetsListState = rememberLazyListState()
    val widgetsEdgeProgress = rememberScrollEdgeProgress(widgetsListState)
    val widgetsContentBackdrop = rememberLayerBackdrop()
    val combinedWidgetsBackdrop = rememberCombinedBackdrop(screenBackdrop, widgetsContentBackdrop)
    val widgetsNeedsCapture = isCurrentPage && widgetsEdgeProgress > 0.001f
    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = widgetsListState,
            modifier = modifier
                .fillMaxSize()
                .layerBackdrop(widgetsContentBackdrop, captureEnabled = widgetsNeedsCapture),
            contentPadding = PaddingValues(
                top = statusBarHeight + 58.dp,
                bottom = 130.dp,
                start = 16.dp,
                end = 16.dp
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Top Widget Sync Card (ClassFlow WidgetsSettingsView)
            item {
                val refreshScope = rememberCoroutineScope()
                LiquidSettingSectionCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(IosOrange),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_settings_widgets),
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "ClassFlow Home Widgets",
                                color = TextPrimary,
                                fontSize = 15.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "$todayClassCount classes today • $pendingTaskCount pending tasks synced",
                                color = TextSecondary,
                                fontSize = 12.sp
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (didRefreshWidgets) IosGreen else IosOrange)
                                .clickable {
                                    didRefreshWidgets = true
                                    refreshScope.launch {
                                        triggerAllWidgetsRefresh(context)
                                    }
                                }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = if (didRefreshWidgets) "Synced" else "Refresh",
                                color = Color.White,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // Today's Classes Preview + Medium | Small Segmented Control
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SettingSectionHeader("Today's Classes Widget")
                    Box(modifier = Modifier.width(176.dp)) {
                        LiquidSegmentedControl(
                            labels = listOf("Medium", "Small"),
                            selectedIndex = if (classesPreviewCompact) 1 else 0,
                            onSelected = { idx -> classesPreviewCompact = (idx == 1) },
                            backdrop = screenBackdrop.toLiquidGlassBackdrop(),
                            height = 32.dp,
                            textStyle = TextStyle(fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
                            textColor = TextPrimary
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                ClassesWidgetPreviewCard(
                    classes = classes,
                    courses = courses,
                    holidays = holidays,
                    compact = classesPreviewCompact
                )
            }

            // Pending Tasks Preview
            item {
                SettingSectionHeader("Pending Tasks Widget")
                TasksWidgetPreviewCard(
                    tasks = tasks,
                    courses = courses
                )
            }

            // Android Pin Actions + 3-Step Guide
            item {
                SettingSectionHeader("Add to Home Screen")
                LiquidSettingSectionCard {
                    SettingItem(
                        iconRes = R.drawable.ic_calendar,
                        iconBgColor = IosBlue,
                        title = "Add Classes Widget",
                        subtitle = "Pin today's classes to your launcher",
                        onClick = {
                            val appWidgetManager = AppWidgetManager.getInstance(context)
                            val myProvider = ComponentName(context, ClassesWidgetReceiver::class.java)
                            if (appWidgetManager.isRequestPinAppWidgetSupported) {
                                val successCallback = PendingIntent.getBroadcast(
                                    context, 0,
                                    Intent(context, ClassesWidgetReceiver::class.java),
                                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                                )
                                appWidgetManager.requestPinAppWidget(myProvider, null, successCallback)
                                Toast.makeText(context, "Adding Classes widget...", Toast.LENGTH_SHORT).show()
                            } else {
                                Toast.makeText(context, "Pinning widgets is not supported by your launcher", Toast.LENGTH_LONG).show()
                            }
                        }
                    )
                    IosSettingDivider()
                    SettingItem(
                        iconRes = R.drawable.ic_task,
                        iconBgColor = Color(0xFFBF5AF2),
                        title = "Add Tasks Widget",
                        subtitle = "Pin pending tasks & priorities to your launcher",
                        onClick = {
                            val appWidgetManager = AppWidgetManager.getInstance(context)
                            val myProvider = ComponentName(context, TasksWidgetReceiver::class.java)
                            if (appWidgetManager.isRequestPinAppWidgetSupported) {
                                val successCallback = PendingIntent.getBroadcast(
                                    context, 0,
                                    Intent(context, TasksWidgetReceiver::class.java),
                                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                                )
                                appWidgetManager.requestPinAppWidget(myProvider, null, successCallback)
                                Toast.makeText(context, "Adding Tasks widget...", Toast.LENGTH_SHORT).show()
                            } else {
                                Toast.makeText(context, "Pinning widgets is not supported by your launcher", Toast.LENGTH_LONG).show()
                            }
                        }
                    )
                    IosSettingDivider()
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        listOf(
                            "1" to "Touch and hold an empty space on your Home Screen and open Widgets.",
                            "2" to "Locate ClassFlow in your widgets list and pick Classes or Tasks.",
                            "3" to "Resize cleanly to Small, Medium, or Large—cards update with 1-tap attendance & task toggles."
                        ).forEach { (step, desc) ->
                            Row(
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(IosOrange),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(step, color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                }
                                Text(desc, color = TextSecondary, fontSize = 12.5.sp, lineHeight = 17.sp)
                            }
                        }
                    }
                }
            }
        }

        IosSubPageHeader(
            title = "Widgets",
            onBack = { onBack() },
            scrollEdgeProgress = widgetsEdgeProgress,
            backdrop = if (widgetsEdgeProgress > 0.001f) combinedWidgetsBackdrop else screenBackdrop
        )
    }
}

@Composable
internal fun SettingsLicensesSubPage(
    modifier: Modifier,
    isCurrentPage: Boolean,
    statusBarHeight: Dp,
    screenBackdrop: Backdrop,
    onBack: () -> Unit
) {
    val licensesListState = rememberLazyListState()
    val licensesEdgeProgress = rememberScrollEdgeProgress(licensesListState)
    val licensesContentBackdrop = rememberLayerBackdrop()
    val combinedLicensesBackdrop = rememberCombinedBackdrop(screenBackdrop, licensesContentBackdrop)
    val licensesNeedsCapture = isCurrentPage && licensesEdgeProgress > 0.001f
    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = licensesListState,
            modifier = modifier
                .fillMaxSize()
                .layerBackdrop(licensesContentBackdrop, captureEnabled = licensesNeedsCapture),
            contentPadding = PaddingValues(
                top = statusBarHeight + 58.dp,
                bottom = 130.dp,
                start = 16.dp,
                end = 16.dp
            )
        ) {
            item {
                LiquidSettingSectionCard {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Android & Open Source Libraries",
                            color = TextPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "• Jetpack Compose & Material 3 (Apache 2.0)\n• Kotlin Coroutines & Flow (Apache 2.0)\n• Dagger Hilt Dependency Injection (Apache 2.0)\n• AndroidX Room & SQLite Engine (Apache 2.0)\n• AndroidX Glance Home Screen Widgets (Apache 2.0)\n• ZXing QR Code & ML Kit Scanning (Apache 2.0)\n• Gemini REST v1beta API Integration\n• Liquid Glass AGSL Engine & RFC 5545 (.ics) Export",
                            color = TextSecondary,
                            fontSize = 13.5.sp,
                            lineHeight = 20.sp
                        )
                    }
                }
            }
        }

        IosSubPageHeader(
            title = "Open Source Licenses",
            onBack = { onBack() },
            scrollEdgeProgress = licensesEdgeProgress,
            backdrop = if (licensesEdgeProgress > 0.001f) combinedLicensesBackdrop else screenBackdrop
        )
    }
}

@Composable
internal fun SettingsPrivacySubPage(
    modifier: Modifier,
    isCurrentPage: Boolean,
    statusBarHeight: Dp,
    screenBackdrop: Backdrop,
    onBack: () -> Unit
) {
    val privacyListState = rememberLazyListState()
    val privacyEdgeProgress = rememberScrollEdgeProgress(privacyListState)
    val privacyContentBackdrop = rememberLayerBackdrop()
    val combinedPrivacyBackdrop = rememberCombinedBackdrop(screenBackdrop, privacyContentBackdrop)
    val privacyNeedsCapture = isCurrentPage && privacyEdgeProgress > 0.001f
    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = privacyListState,
            modifier = modifier
                .fillMaxSize()
                .layerBackdrop(privacyContentBackdrop, captureEnabled = privacyNeedsCapture),
            contentPadding = PaddingValues(
                top = statusBarHeight + 58.dp,
                bottom = 130.dp,
                start = 16.dp,
                end = 16.dp
            )
        ) {
            item {
                LiquidSettingSectionCard {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Local-First Privacy",
                            color = TextPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "All academic schedules, attendance logs, tasks, exams, and course attachments stay stored privately on your device inside ClassFlow's local Room/SQLite database.\n\nNo personal analytics, ads, or timetable telemetry is uploaded to third-party servers. If you configure an optional Gemini API key for Flow AI, requests are sent directly from your device using your own key.",
                            color = TextSecondary,
                            fontSize = 13.5.sp,
                            lineHeight = 20.sp
                        )
                    }
                }
            }
        }

        IosSubPageHeader(
            title = "Privacy Policy",
            onBack = { onBack() },
            scrollEdgeProgress = privacyEdgeProgress,
            backdrop = if (privacyEdgeProgress > 0.001f) combinedPrivacyBackdrop else screenBackdrop
        )
    }
}
