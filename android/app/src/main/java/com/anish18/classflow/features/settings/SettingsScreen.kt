package com.anish18.classflow.features.settings

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.widget.Toast
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.app.PendingIntent
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import com.anish18.classflow.core.data.model.isActiveOnDate
import com.anish18.classflow.core.designsystem.components.IosIconBadge
import com.anish18.classflow.core.designsystem.components.toLiquidGlassBackdrop
import com.anish18.classflow.core.designsystem.glass.agsl.components.LiquidGlassMenu
import com.anish18.classflow.core.designsystem.glass.agsl.components.LiquidGlassMenuDivider
import com.anish18.classflow.core.designsystem.glass.agsl.components.LiquidGlassMenuHairline
import com.anish18.classflow.core.designsystem.glass.agsl.components.LiquidGlassMenuItem
import com.anish18.classflow.core.designsystem.glass.agsl.components.liquidMenuItemReveal
import com.anish18.classflow.core.designsystem.glass.agsl.components.LiquidSegmentedControl
import com.anish18.classflow.core.designsystem.glass.agsl.components.liquidMenuAnchor
import com.anish18.classflow.core.widgets.ClassesWidgetReceiver
import com.anish18.classflow.core.widgets.TasksWidgetReceiver
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import com.anish18.classflow.core.designsystem.components.IosIconBadge
import androidx.compose.ui.res.painterResource
import com.anish18.classflow.R
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.hilt.navigation.compose.hiltViewModel
import com.anish18.classflow.core.data.model.Semester
import com.anish18.classflow.core.designsystem.components.LiquidToggle
import com.anish18.classflow.core.designsystem.components.LiquidButton
import com.anish18.classflow.core.designsystem.components.LiquidIconButton
import com.anish18.classflow.core.designsystem.components.LocalBackdrop
import com.anish18.classflow.core.designsystem.components.CupertinoTopAppBar
import androidx.compose.animation.*
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.GlobalHistogramBinarizer
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.BarcodeFormat
import com.google.zxing.MultiFormatWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.anish18.classflow.core.designsystem.theme.ThemeState
import androidx.compose.animation.core.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalOverscrollConfiguration
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import com.anish18.classflow.core.designsystem.glass.backdrop.Backdrop
import com.anish18.classflow.core.designsystem.glass.backdrop.drawBackdrop
import com.anish18.classflow.core.designsystem.glass.backdrop.effects.blur
import com.anish18.classflow.core.designsystem.glass.backdrop.effects.lens
import com.anish18.classflow.core.designsystem.glass.backdrop.effects.vibrancy
import com.anish18.classflow.core.designsystem.glass.backdrop.effects.runtimeShaderEffect
import com.anish18.classflow.core.designsystem.glass.backdrop.highlight.Highlight
import com.anish18.classflow.core.designsystem.glass.backdrop.backdrops.rememberCombinedBackdrop
import com.anish18.classflow.core.designsystem.glass.backdrop.backdrops.rememberLayerBackdrop
import com.anish18.classflow.core.designsystem.glass.backdrop.backdrops.layerBackdrop
import com.anish18.classflow.core.designsystem.glass.shapes.RoundedRectangle
import com.anish18.classflow.core.designsystem.glass.shapes.Capsule
import com.anish18.classflow.core.designsystem.glass.backdrop.drawPlainBackdrop
import com.anish18.classflow.core.designsystem.glass.backdrop.shadow.Shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.platform.LocalDensity

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import com.anish18.classflow.core.designsystem.components.LiquidCard
import com.anish18.classflow.core.designsystem.components.LiquidContextMenu
import com.anish18.classflow.core.designsystem.components.LiquidPillButton
import com.anish18.classflow.core.designsystem.components.LiquidDialog
import com.anish18.classflow.core.designsystem.components.LiquidHeader
import com.anish18.classflow.core.designsystem.components.GlassTextButton
import com.anish18.classflow.core.designsystem.components.LiquidButton
import com.anish18.classflow.core.designsystem.components.LiquidDialogButton
import com.anish18.classflow.core.designsystem.components.AppTextField
import com.anish18.classflow.core.designsystem.components.AddSemesterLiquidDialog
import com.anish18.classflow.core.designsystem.components.ClassesWidgetPreviewCard
import com.anish18.classflow.core.designsystem.components.LiquidDeleteConfirmationDialog
import com.anish18.classflow.core.designsystem.components.TasksWidgetPreviewCard
import com.anish18.classflow.core.designsystem.components.WheelPicker
import com.anish18.classflow.core.designsystem.components.LocalHazeState
import com.anish18.classflow.core.designsystem.components.LocalScreenHazeState
import com.anish18.classflow.core.designsystem.components.LocalLiquidGlassBackdrop
import com.anish18.classflow.core.designsystem.components.toLiquidGlassBackdrop
import com.anish18.classflow.features.holiday.AddHolidayLiquidDialog
import androidx.compose.runtime.saveable.rememberSaveable
import com.anish18.classflow.core.designsystem.components.WheelDatePickerContent
import com.anish18.classflow.core.designsystem.components.WheelDatePickerInline
import com.anish18.classflow.core.designsystem.components.iosClickable
import com.anish18.classflow.core.designsystem.theme.*
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.haze
import dev.chrisbanes.haze.hazeChild
import java.io.File
import com.anish18.classflow.core.alarm.NotificationHelper
import com.anish18.classflow.core.alarm.AlarmScheduler

enum class SettingsPage {
    MAIN,
    NOTIFICATIONS,
    APPEARANCE,
    WIDGETS,
    LICENSES,
    PRIVACY
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalAnimationApi::class)
@Composable
fun SettingsScreen(
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
    onNavigateToHelp: () -> Unit = {},
    onNavigateToAbout: () -> Unit = {},
    onOpenFlowAi: () -> Unit = {},
    @Suppress("UNUSED_PARAMETER") onStartTutorial: () -> Unit = {},
    searchQuery: String = "",
    onSearchQueryChange: (String) -> Unit = {},
    onSearchResultSelected: () -> Unit = {}
) {
    var currentPage by remember { mutableStateOf(SettingsPage.MAIN) }
    LaunchedEffect(searchQuery) {
        if (searchQuery.isNotEmpty() && currentPage != SettingsPage.MAIN) {
            currentPage = SettingsPage.MAIN
        }
    }
    BackHandler(enabled = currentPage != SettingsPage.MAIN) {
        currentPage = SettingsPage.MAIN
    }
    val semesters by viewModel.semesters.collectAsState()
    val activeSemester by viewModel.activeSemester.collectAsState()
    val courses by viewModel.courses.collectAsState()
    val classes by viewModel.classes.collectAsState()
    val tasks by viewModel.tasks.collectAsState()
    val holidays by viewModel.holidays.collectAsState()
    val geminiApiKey by viewModel.geminiApiKey.collectAsState()
    val geminiModel by viewModel.geminiModel.collectAsState()
    val localHazeState = remember { HazeState() }
    val screenBackdrop = LocalBackdrop.current
    val settingsContentBackdrop = rememberLayerBackdrop()
    val combinedSettingsBackdrop = rememberCombinedBackdrop(screenBackdrop, settingsContentBackdrop)

    val context = androidx.compose.ui.platform.LocalContext.current

    var showAddDialog by remember { mutableStateOf(false) }
    var showGeminiDialog by remember { mutableStateOf(false) }
    var showSemesterSelectDialog by remember { mutableStateOf(false) }
    var showSemesterMenu by remember { mutableStateOf(false) }
    var semesterMenuAnchor by remember { mutableStateOf<Rect?>(null) }
    var showShareMenu by remember { mutableStateOf(false) }
    var shareMenuAnchor by remember { mutableStateOf<Rect?>(null) }
    var showImportMenu by remember { mutableStateOf(false) }
    var importMenuAnchor by remember { mutableStateOf<Rect?>(null) }
    var showPasteBackupDialog by remember { mutableStateOf(false) }
    var showClearDataDialog by remember { mutableStateOf(false) }
    var showClassPickerSheet by remember { mutableStateOf(false) }
    var isClassPickerActive by remember { mutableStateOf(false) }
    var showTaskPickerSheet by remember { mutableStateOf(false) }
    var isTaskPickerActive by remember { mutableStateOf(false) }
    var classPillBounds by remember { mutableStateOf<Rect?>(null) }
    var taskPillBounds by remember { mutableStateOf<Rect?>(null) }
    
    // Semester Edit/Delete Dialog states
    var selectedSemesterToEdit by remember { mutableStateOf<Semester?>(null) }
    var showEditSemesterDialog by remember { mutableStateOf(false) }
    var editSemesterName by remember { mutableStateOf("") }
    var editSemesterStartDate by remember { mutableStateOf("") }
    var editSemesterEndDate by remember { mutableStateOf("") }

    var selectedSemesterToDelete by remember { mutableStateOf<Semester?>(null) }
    var showDeleteSemesterWarning by remember { mutableStateOf(false) }
    
    // Share/Import QR display & dialog states
    var showShareDialog by remember { mutableStateOf(false) }
    var showImportDialog by remember { mutableStateOf(false) }
    var showQrCodeDisplay by remember { mutableStateOf(false) }
    var qrBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var showHolidayManagerDialog by remember { mutableStateOf(false) }
    var showLoadDemoDialog by remember { mutableStateOf(false) }
    var showDndPermissionDialog by remember { mutableStateOf(false) }

    // Persistent setting states
    val notificationsEnabled by viewModel.notificationsEnabled.collectAsState()
    val classReminderBuffer by viewModel.classReminderBuffer.collectAsState()
    val taskReminderEnabled by viewModel.taskReminderEnabled.collectAsState()
    val taskReminderBuffer by viewModel.taskReminderBuffer.collectAsState()
    val examReminderEnabled by viewModel.examReminderEnabled.collectAsState()
    val coroutineScope = rememberCoroutineScope()
    val liveScanner = remember { GmsBarcodeScanning.getClient(context) }

    val classBufferOptions = listOf(
        5 to "5 mins before",
        10 to "10 mins before",
        15 to "15 mins before",
        30 to "30 mins before",
        60 to "60 mins before"
    )

    val taskBufferOptions = listOf(
        10 to "10 mins before",
        30 to "30 mins before",
        60 to "1 hour before",
        120 to "2 hours before",
        240 to "4 hours before"
    )

    // File Picker for restoring JSON backups
    val jsonFilePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let {
            try {
                val inputStream = context.contentResolver.openInputStream(uri)
                val json = inputStream?.use { stream ->
                    stream.bufferedReader().use { it.readText() }
                } ?: ""
                
                if (json.isNotEmpty()) {
                    viewModel.restoreBackup(json) { success ->
                        val msg = if (success) "Backup restored successfully!" else "Failed to restore backup."
                        Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
                Toast.makeText(context, "Error reading backup file.", Toast.LENGTH_LONG).show()
            }
        }
    }

    // Image Picker for scanning QR from photo gallery / screenshot
    val qrImagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let {
            try {
                val inputStream = context.contentResolver.openInputStream(uri)
                val bitmap = BitmapFactory.decodeStream(inputStream)
                if (bitmap != null) {
                    // Method 1: Google ML Kit Barcode Scanner (Deep Neural Network, works great on screenshots with surrounding UI)
                    val inputImage = InputImage.fromBitmap(bitmap, 0)
                    val scanner = BarcodeScanning.getClient(
                        BarcodeScannerOptions.Builder()
                            .setBarcodeFormats(com.google.mlkit.vision.barcode.common.Barcode.FORMAT_QR_CODE)
                            .build()
                    )
                    scanner.process(inputImage)
                        .addOnSuccessListener { barcodes ->
                            val rawValue = barcodes.firstOrNull()?.rawValue
                            if (!rawValue.isNullOrEmpty()) {
                                viewModel.restoreBackup(rawValue) { success ->
                                    val msg = if (success) "Classmate timetable imported successfully!" else "Invalid QR code timetable data."
                                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                }
                            } else {
                                decodeWithZxingFallback(bitmap, context, viewModel)
                            }
                        }
                        .addOnFailureListener {
                            decodeWithZxingFallback(bitmap, context, viewModel)
                        }
                } else {
                    Toast.makeText(context, "Could not open selected image.", Toast.LENGTH_LONG).show()
                }
            } catch (e: Exception) {
                e.printStackTrace()
                Toast.makeText(context, "No valid QR code found in selected image.", Toast.LENGTH_LONG).show()
            }
        }
    }

    val statusBarHeight = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val IosRed = Color(0xFFFF3B30)
    val IosOrange = Color(0xFFFF9500)
    val IosGreen = Color(0xFF34C759)
    val IosBlue = Color(0xFF007AFF)
    val IosTeal = Color(0xFF30B0C7)
    val IosIndigo = Color(0xFF5856D6)
    val IosGray = Color(0xFF8E8E93)

    AnimatedContent(
        targetState = currentPage,
        transitionSpec = {
            if (targetState != SettingsPage.MAIN) {
                (slideInHorizontally(
                    initialOffsetX = { fullWidth -> fullWidth },
                    animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing)
                ) + fadeIn(animationSpec = tween(250))).togetherWith(
                    slideOutHorizontally(
                        targetOffsetX = { fullWidth -> -fullWidth / 3 },
                        animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing)
                    ) + fadeOut(animationSpec = tween(150))
                )
            } else {
                (slideInHorizontally(
                    initialOffsetX = { fullWidth -> -fullWidth / 3 },
                    animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing)
                ) + fadeIn(animationSpec = tween(250))).togetherWith(
                    slideOutHorizontally(
                        targetOffsetX = { fullWidth -> fullWidth },
                        animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing)
                    ) + fadeOut(animationSpec = tween(150))
                )
            }
        },
        label = "SettingsPageTransition",
        modifier = Modifier.fillMaxSize()
    ) { page ->
        when (page) {
            SettingsPage.MAIN -> {
                Box(modifier = Modifier.fillMaxSize()) {
                    val q = searchQuery.trim().lowercase()
                    val showAll = q.isEmpty()
                    val mainScrollState = rememberLazyListState()
                    val density = LocalDensity.current
                    val scrollOffset by remember {
                        derivedStateOf {
                            if (mainScrollState.firstVisibleItemIndex == 0) {
                                mainScrollState.firstVisibleItemScrollOffset.toFloat()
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
                            mainScrollState.firstVisibleItemIndex == 0 &&
                                mainScrollState.firstVisibleItemScrollOffset < with(density) { 36.dp.toPx() }
                        }
                    }

                    @OptIn(ExperimentalFoundationApi::class)
                    CompositionLocalProvider(
                        LocalOverscrollConfiguration provides null
                    ) {
                        val imeBottom = WindowInsets.ime.asPaddingValues().calculateBottomPadding()
                        LazyColumn(
                            state = mainScrollState,
                            modifier = modifier
                                .fillMaxSize()
                                .layerBackdrop(settingsContentBackdrop)
                                .haze(localHazeState),
                            contentPadding = PaddingValues(
                                top = statusBarHeight + 10.dp,
                                bottom = if (imeBottom > 0.dp) imeBottom + 70.dp else 130.dp,
                                start = 16.dp,
                                end = 16.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            item(key = "settings_navigation_title") {
                                Text(
                                    text = "Settings",
                                    fontSize = 32.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = InterFontFamily,
                                    color = TextPrimary,
                                    letterSpacing = (-0.5).sp,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 4.dp, end = 4.dp, top = 2.dp, bottom = 2.dp)
                                )
                            }

                            if (showAll) {
                                // Section 1: Academic
                                item {
                                    SettingSectionHeader("Academic")
                                    LiquidSettingSectionCard {
                                        Box {
                                            SettingItem(
                                                iconRes = R.drawable.ic_course,
                                                iconBgColor = IosBlue,
                                                title = "Current Semester",
                                                showChevron = false,
                                                onClick = { showSemesterMenu = true },
                                                trailingContent = {
                                                    SettingsMenuPillButton(
                                                        text = activeSemester?.name ?: "All Semesters",
                                                        tint = IosBlue,
                                                        onAnchorBounds = { semesterMenuAnchor = it },
                                                        onClick = { showSemesterMenu = true }
                                                    )
                                                }
                                            )
                                            semesterMenuAnchor?.let { anchor ->
                                                val menuBlue = if (ThemeState.isDark) Color(0xFF0A84FF) else Color(0xFF007AFF)
                                                LiquidGlassMenu(
                                                    expanded = showSemesterMenu,
                                                    onDismissRequest = { showSemesterMenu = false },
                                                    anchorBounds = anchor,
                                                    backdrop = combinedSettingsBackdrop.toLiquidGlassBackdrop(),
                                                    width = 230.dp,
                                                    openOutsideAnchor = true
                                                ) {
                                                    var semRowIdx = 0
                                                    semesters.forEachIndexed { idx, sem ->
                                                        if (idx > 0) {
                                                            LiquidGlassMenuHairline(modifier = Modifier.liquidMenuItemReveal(semRowIdx++))
                                                        }
                                                        LiquidGlassMenuItem(
                                                            text = if (sem.isActive) "${sem.name} (Active)" else sem.name,
                                                            selected = sem.isActive,
                                                            selectedColor = menuBlue,
                                                            modifier = Modifier.liquidMenuItemReveal(semRowIdx++),
                                                            leadingIcon = {
                                                                Icon(
                                                                    imageVector = if (sem.isActive) Icons.Default.CheckCircle else Icons.Default.CalendarToday,
                                                                    contentDescription = null,
                                                                    tint = menuBlue,
                                                                    modifier = Modifier.size(18.dp)
                                                                )
                                                            },
                                                            onClick = {
                                                                showSemesterMenu = false
                                                                viewModel.setActiveSemester(sem.id)
                                                            }
                                                        )
                                                    }
                                                    if (semesters.isNotEmpty()) {
                                                        LiquidGlassMenuDivider(modifier = Modifier.liquidMenuItemReveal(semRowIdx++))
                                                    }
                                                    LiquidGlassMenuItem(
                                                        text = "Add New Semester",
                                                        selectedColor = menuBlue,
                                                        modifier = Modifier.liquidMenuItemReveal(semRowIdx++),
                                                        leadingIcon = {
                                                            Icon(
                                                                imageVector = Icons.Default.AddCircleOutline,
                                                                contentDescription = null,
                                                                tint = menuBlue,
                                                                modifier = Modifier.size(18.dp)
                                                            )
                                                        },
                                                        onClick = {
                                                            showSemesterMenu = false
                                                            showAddDialog = true
                                                        }
                                                    )
                                                    if (semesters.isNotEmpty()) {
                                                        LiquidGlassMenuHairline(modifier = Modifier.liquidMenuItemReveal(semRowIdx++))
                                                        LiquidGlassMenuItem(
                                                            text = "Manage Semesters",
                                                            selectedColor = menuBlue,
                                                            modifier = Modifier.liquidMenuItemReveal(semRowIdx),
                                                            leadingIcon = {
                                                                Icon(
                                                                    imageVector = Icons.Default.Tune,
                                                                    contentDescription = null,
                                                                    tint = menuBlue,
                                                                    modifier = Modifier.size(18.dp)
                                                                )
                                                            },
                                                            onClick = {
                                                                showSemesterMenu = false
                                                                showSemesterSelectDialog = true
                                                            }
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        IosSettingDivider()
                                        SettingItem(
                                            iconRes = R.drawable.ic_settings_add,
                                            iconBgColor = IosTeal,
                                            title = "Add Semester",
                                            onClick = { showAddDialog = true }
                                        )
                                        IosSettingDivider()
                                        SettingItem(
                                            iconRes = R.drawable.ic_holiday,
                                            iconBgColor = IosGreen,
                                            title = "Academic Holidays",
                                            statusValue = if (holidays.isEmpty()) "None" else "${holidays.size}",
                                            statusColor = if (holidays.isEmpty()) Color(0xFF8E8E93) else IosGreen,
                                            onClick = { showHolidayManagerDialog = true }
                                        )
                                    }
                                }

                                // Section 2: Intelligence
                                item {
                                    val isConnected = !geminiApiKey.isNullOrBlank()
                                    val purpleAccent = Color(0xFF9E59F2)
                                    SettingSectionHeader("Intelligence")
                                    LiquidSettingSectionCard {
                                        SettingItem(
                                            iconRes = R.drawable.ic_settings_sparkles,
                                            iconBgColor = purpleAccent,
                                            title = "Flow AI & Gemini",
                                            statusValue = if (isConnected) "Connected" else "Setup",
                                            statusColor = if (isConnected) IosGreen else purpleAccent,
                                            onClick = { onOpenFlowAi() }
                                        )
                                    }
                                }

                                // Section 3: Preferences
                                item {
                                    SettingSectionHeader("Preferences")
                                    LiquidSettingSectionCard {
                                        SettingItem(
                                            iconRes = R.drawable.ic_settings_bell,
                                            iconBgColor = IosRed,
                                            title = "Notifications",
                                            statusValue = if (notificationsEnabled) "${classReminderBuffer}m before" else "Off",
                                            statusColor = if (notificationsEnabled) IosBlue else IosGray,
                                            onClick = { currentPage = SettingsPage.NOTIFICATIONS }
                                        )
                                        IosSettingDivider()
                                        SettingItem(
                                            iconRes = if (ThemeState.isDark) R.drawable.ic_settings_moon else R.drawable.ic_settings_sun,
                                            iconBgColor = IosIndigo,
                                            title = "Appearance",
                                            statusValue = if (ThemeState.isDark) "Dark" else "Light",
                                            onClick = { currentPage = SettingsPage.APPEARANCE }
                                        )
                                        IosSettingDivider()
                                        SettingItem(
                                            iconRes = R.drawable.ic_settings_widgets,
                                            iconBgColor = IosOrange,
                                            title = "Widgets",
                                            statusValue = "2 Widgets",
                                            statusColor = IosOrange,
                                            onClick = { currentPage = SettingsPage.WIDGETS }
                                        )
                                    }
                                }

                                // Section 4: Data & Backup
                                item {
                                    SettingSectionHeader("Data & Backup")
                                    LiquidSettingSectionCard {
                                        Box {
                                            SettingItem(
                                                iconRes = R.drawable.ic_settings_share,
                                                iconBgColor = IosBlue,
                                                title = "Share Timetable",
                                                showChevron = false,
                                                trailingContent = {
                                                    SettingsMenuPillButton(
                                                        text = "Share",
                                                        tint = IosBlue,
                                                        onAnchorBounds = { shareMenuAnchor = it },
                                                        onClick = { showShareMenu = true }
                                                    )
                                                },
                                                onClick = { showShareMenu = true }
                                            )
                                            shareMenuAnchor?.let { anchor ->
                                                val menuBlue = if (ThemeState.isDark) Color(0xFF0A84FF) else Color(0xFF007AFF)
                                                LiquidGlassMenu(
                                                    expanded = showShareMenu,
                                                    onDismissRequest = { showShareMenu = false },
                                                    anchorBounds = anchor,
                                                    backdrop = combinedSettingsBackdrop.toLiquidGlassBackdrop(),
                                                    width = 210.dp,
                                                    openOutsideAnchor = true
                                                ) {
                                                    var shareIdx = 0
                                                    LiquidGlassMenuItem(
                                                        text = "Show QR Code",
                                                        selectedColor = menuBlue,
                                                        modifier = Modifier.liquidMenuItemReveal(shareIdx++),
                                                        leadingIcon = {
                                                            Icon(
                                                                imageVector = Icons.Default.QrCode,
                                                                contentDescription = null,
                                                                tint = menuBlue,
                                                                modifier = Modifier.size(18.dp)
                                                            )
                                                        },
                                                        onClick = {
                                                            showShareMenu = false
                                                            viewModel.generateQRSharingPayload { payload ->
                                                                val qrBmp = generateQrCodeBitmapHelper(payload)
                                                                if (qrBmp != null) {
                                                                    qrBitmap = qrBmp
                                                                    showQrCodeDisplay = true
                                                                } else {
                                                                    Toast.makeText(context, "Timetable too large for QR Code. Exporting as file...", Toast.LENGTH_LONG).show()
                                                                    viewModel.exportBackup { backupJson ->
                                                                        shareFileHelper(context, "classflow_timetable.json", backupJson, "application/json")
                                                                    }
                                                                }
                                                            }
                                                        }
                                                    )
                                                    LiquidGlassMenuHairline(modifier = Modifier.liquidMenuItemReveal(shareIdx++))
                                                    LiquidGlassMenuItem(
                                                        text = "Share JSON Backup",
                                                        selectedColor = menuBlue,
                                                        modifier = Modifier.liquidMenuItemReveal(shareIdx),
                                                        leadingIcon = {
                                                            Icon(
                                                                imageVector = Icons.Default.Share,
                                                                contentDescription = null,
                                                                tint = menuBlue,
                                                                modifier = Modifier.size(18.dp)
                                                            )
                                                        },
                                                        onClick = {
                                                            showShareMenu = false
                                                            viewModel.exportBackup { json ->
                                                                shareFileHelper(context, "classflow_backup.json", json, "application/json")
                                                            }
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                        IosSettingDivider()
                                        Box {
                                            SettingItem(
                                                iconRes = R.drawable.ic_settings_import,
                                                iconBgColor = IosGreen,
                                                title = "Import Timetable",
                                                showChevron = false,
                                                trailingContent = {
                                                    SettingsMenuPillButton(
                                                        text = "Import",
                                                        tint = IosGreen,
                                                        onAnchorBounds = { importMenuAnchor = it },
                                                        onClick = { showImportMenu = true }
                                                    )
                                                },
                                                onClick = { showImportMenu = true }
                                            )
                                            importMenuAnchor?.let { anchor ->
                                                val menuGreen = Color(0xFF34C759)
                                                LiquidGlassMenu(
                                                    expanded = showImportMenu,
                                                    onDismissRequest = { showImportMenu = false },
                                                    anchorBounds = anchor,
                                                    backdrop = combinedSettingsBackdrop.toLiquidGlassBackdrop(),
                                                    width = 220.dp,
                                                    openOutsideAnchor = true
                                                ) {
                                                    var importIdx = 0
                                                    LiquidGlassMenuItem(
                                                        text = "Scan QR Code",
                                                        selectedColor = menuGreen,
                                                        modifier = Modifier.liquidMenuItemReveal(importIdx++),
                                                        leadingIcon = {
                                                            Icon(
                                                                imageVector = Icons.Default.QrCodeScanner,
                                                                contentDescription = null,
                                                                tint = menuGreen,
                                                                modifier = Modifier.size(18.dp)
                                                            )
                                                        },
                                                        onClick = {
                                                            showImportMenu = false
                                                            liveScanner.startScan()
                                                                .addOnSuccessListener { barcode: Barcode ->
                                                                    val payload = barcode.rawValue
                                                                    if (!payload.isNullOrEmpty()) {
                                                                        viewModel.restoreBackup(payload) { success ->
                                                                            Toast.makeText(
                                                                                context,
                                                                                if (success) "Timetable imported successfully." else "Invalid QR code timetable data.",
                                                                                Toast.LENGTH_LONG
                                                                            ).show()
                                                                        }
                                                                    }
                                                                }
                                                                .addOnFailureListener {
                                                                    Toast.makeText(context, "Scanning failed or cancelled.", Toast.LENGTH_SHORT).show()
                                                                }
                                                        }
                                                    )
                                                    LiquidGlassMenuHairline(modifier = Modifier.liquidMenuItemReveal(importIdx++))
                                                    LiquidGlassMenuItem(
                                                        text = "Scan QR Screenshot",
                                                        selectedColor = menuGreen,
                                                        modifier = Modifier.liquidMenuItemReveal(importIdx++),
                                                        leadingIcon = {
                                                            Icon(
                                                                imageVector = Icons.Default.Image,
                                                                contentDescription = null,
                                                                tint = menuGreen,
                                                                modifier = Modifier.size(18.dp)
                                                            )
                                                        },
                                                        onClick = {
                                                            showImportMenu = false
                                                            qrImagePickerLauncher.launch("image/*")
                                                        }
                                                    )
                                                    LiquidGlassMenuHairline(modifier = Modifier.liquidMenuItemReveal(importIdx++))
                                                    LiquidGlassMenuItem(
                                                        text = "Import JSON File",
                                                        selectedColor = menuGreen,
                                                        modifier = Modifier.liquidMenuItemReveal(importIdx++),
                                                        leadingIcon = {
                                                            Icon(
                                                                imageVector = Icons.Default.FolderOpen,
                                                                contentDescription = null,
                                                                tint = menuGreen,
                                                                modifier = Modifier.size(18.dp)
                                                            )
                                                        },
                                                        onClick = {
                                                            showImportMenu = false
                                                            jsonFilePickerLauncher.launch("application/json")
                                                        }
                                                    )
                                                    LiquidGlassMenuHairline(modifier = Modifier.liquidMenuItemReveal(importIdx++))
                                                    LiquidGlassMenuItem(
                                                        text = "Paste Backup",
                                                        selectedColor = menuGreen,
                                                        modifier = Modifier.liquidMenuItemReveal(importIdx),
                                                        leadingIcon = {
                                                            Icon(
                                                                imageVector = Icons.Default.ContentPaste,
                                                                contentDescription = null,
                                                                tint = menuGreen,
                                                                modifier = Modifier.size(18.dp)
                                                            )
                                                        },
                                                        onClick = {
                                                            showImportMenu = false
                                                            showPasteBackupDialog = true
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                        IosSettingDivider()
                                        SettingItem(
                                            iconRes = R.drawable.ic_calendar,
                                            iconBgColor = IosOrange,
                                            title = "Export Calendar (.ics)",
                                            showChevron = false,
                                            onClick = {
                                                viewModel.exportIcsCalendar { icsText ->
                                                    shareFileHelper(context, "classflow_calendar.ics", icsText, "text/calendar")
                                                }
                                            }
                                        )
                                        IosSettingDivider()
                                        SettingItem(
                                            iconRes = R.drawable.ic_settings_add,
                                            iconBgColor = IosTeal,
                                            title = "Load Sample Data",
                                            showChevron = false,
                                            onClick = { showLoadDemoDialog = true }
                                        )
                                        IosSettingDivider()
                                        SettingItem(
                                            iconRes = R.drawable.ic_settings_trash,
                                            iconBgColor = IosRed,
                                            title = "Clear All Data",
                                            isDestructive = true,
                                            showChevron = false,
                                            onClick = { showClearDataDialog = true }
                                        )
                                    }
                                }

                                // Section 5: Support & About
                                item {
                                    SettingSectionHeader("Support & About")
                                    LiquidSettingSectionCard {
                                        SettingItem(
                                            iconRes = R.drawable.ic_settings_help,
                                            iconBgColor = IosOrange,
                                            title = "Help & User Guide",
                                            onClick = { onNavigateToHelp() }
                                        )
                                        IosSettingDivider()
                                        SettingItem(
                                            iconRes = R.drawable.ic_settings_licenses,
                                            iconBgColor = IosBlue,
                                            title = "Open Source Licenses",
                                            onClick = { currentPage = SettingsPage.LICENSES }
                                        )
                                        IosSettingDivider()
                                        SettingItem(
                                            iconRes = R.drawable.ic_settings_shield,
                                            iconBgColor = IosGreen,
                                            title = "Privacy Policy",
                                            onClick = { currentPage = SettingsPage.PRIVACY }
                                        )
                                        IosSettingDivider()
                                        SettingItem(
                                            iconRes = R.drawable.ic_settings_about,
                                            iconBgColor = IosIndigo,
                                            title = "About ClassFlow",
                                            statusValue = "v2.5.9",
                                            onClick = { onNavigateToAbout() }
                                        )
                                    }
                                }
                            } else {
                                // Search Results (1:1 iOS SearchableSettingEntry filtering)
                                item {
                                    SettingSectionHeader("Search Results")
                                    val matches = remember(q) {
                                        val matchTerms = listOf(
                                            listOf("manage semesters", "semester", "term", "active", "switch") to "semester",
                                            listOf("add semester", "new semester", "term") to "add_semester",
                                            listOf("academic holidays", "holiday", "holidays", "vacation", "break") to "holidays",
                                            listOf("flow ai", "gemini", "assistant", "api key", "ai") to "flow_ai",
                                            listOf("gemini api key", "configure gemini", "model") to "gemini_key",
                                            listOf("class notifications", "notifications", "alerts", "buffer") to "notifications",
                                            listOf("task reminders", "task deadlines", "exam reminders", "exams", "tasks") to "task_reminders",
                                            listOf("appearance", "dark mode", "light mode", "theme", "color") to "appearance",
                                            listOf("widgets", "home screen", "classes widget", "tasks widget") to "widgets",
                                            listOf("share timetable", "qr code", "json", "backup") to "share",
                                            listOf("import timetable", "restore", "cf1", "scan", "paste") to "import",
                                            listOf("export calendar", "ics", "calendar") to "ics",
                                            listOf("load sample data", "demo", "sample", "reset") to "sample",
                                            listOf("clear all data", "delete", "wipe") to "clear",
                                            listOf("help", "user guide", "faq", "guide") to "help",
                                            listOf("open source licenses", "licenses") to "licenses",
                                            listOf("privacy policy", "privacy", "security") to "privacy",
                                            listOf("about classflow", "about", "version", "developer", "stats") to "about"
                                        )
                                        matchTerms.filter { (keys, _) ->
                                            keys.any { k -> k.contains(q) || q.contains(k) }
                                        }.map { it.second }
                                    }

                                    if (matches.isEmpty()) {
                                        LiquidSettingSectionCard {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 24.dp, vertical = 28.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Search,
                                                    contentDescription = null,
                                                    tint = TextSecondary,
                                                    modifier = Modifier.size(28.dp)
                                                )
                                                Text(
                                                    text = "No settings match \"$searchQuery\"",
                                                    color = TextPrimary,
                                                    fontSize = 15.sp,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                                Text(
                                                    text = "Try searching for notifications, widgets, appearance, holidays, or export.",
                                                    color = TextSecondary,
                                                    fontSize = 12.5.sp,
                                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                                )
                                            }
                                        }
                                    } else {
                                        LiquidSettingSectionCard {
                                            matches.forEachIndexed { idx, id ->
                                                if (idx > 0) IosSettingDivider()
                                                when (id) {
                                                    "semester" -> SettingItem(
                                                        iconRes = R.drawable.ic_course,
                                                        iconBgColor = IosBlue,
                                                        title = "Manage Semesters",
                                                        statusValue = "Academic",
                                                        onClick = {
                                                            onSearchResultSelected()
                                                            showSemesterSelectDialog = true
                                                        }
                                                    )
                                                    "add_semester" -> SettingItem(
                                                        iconRes = R.drawable.ic_settings_add,
                                                        iconBgColor = IosTeal,
                                                        title = "Add Semester",
                                                        statusValue = "Academic",
                                                        onClick = {
                                                            onSearchResultSelected()
                                                            showAddDialog = true
                                                        }
                                                    )
                                                    "holidays" -> SettingItem(
                                                        iconRes = R.drawable.ic_holiday,
                                                        iconBgColor = IosGreen,
                                                        title = "Academic Holidays",
                                                        statusValue = "Academic",
                                                        onClick = {
                                                            onSearchResultSelected()
                                                            showHolidayManagerDialog = true
                                                        }
                                                    )
                                                    "flow_ai" -> SettingItem(
                                                        iconRes = R.drawable.ic_settings_sparkles,
                                                        iconBgColor = Color(0xFF9E59F2),
                                                        title = "Flow AI & Gemini",
                                                        statusValue = "Intelligence",
                                                        onClick = {
                                                            onSearchResultSelected()
                                                            onOpenFlowAi()
                                                        }
                                                    )
                                                    "gemini_key" -> SettingItem(
                                                        iconRes = R.drawable.ic_settings_sparkles,
                                                        iconBgColor = Color(0xFF8B5CF6),
                                                        title = "Gemini API Key & Model",
                                                        statusValue = "Intelligence",
                                                        onClick = {
                                                            onSearchResultSelected()
                                                            showGeminiDialog = true
                                                        }
                                                    )
                                                    "notifications" -> SettingItem(
                                                        iconRes = R.drawable.ic_settings_bell,
                                                        iconBgColor = IosRed,
                                                        title = "Class Notifications",
                                                        statusValue = "Notifications",
                                                        onClick = {
                                                            onSearchResultSelected()
                                                            currentPage = SettingsPage.NOTIFICATIONS
                                                        }
                                                    )
                                                    "task_reminders" -> SettingItem(
                                                        iconRes = R.drawable.ic_task,
                                                        iconBgColor = IosOrange,
                                                        title = "Task & Exam Reminders",
                                                        statusValue = "Notifications",
                                                        onClick = {
                                                            onSearchResultSelected()
                                                            currentPage = SettingsPage.NOTIFICATIONS
                                                        }
                                                    )
                                                    "appearance" -> SettingItem(
                                                        iconRes = R.drawable.ic_settings_moon,
                                                        iconBgColor = IosIndigo,
                                                        title = "Dark Mode & Appearance",
                                                        statusValue = "Appearance",
                                                        onClick = {
                                                            onSearchResultSelected()
                                                            currentPage = SettingsPage.APPEARANCE
                                                        }
                                                    )
                                                    "widgets" -> SettingItem(
                                                        iconRes = R.drawable.ic_settings_widgets,
                                                        iconBgColor = IosOrange,
                                                        title = "Home & Lock Screen Widgets",
                                                        statusValue = "Widgets",
                                                        onClick = {
                                                            onSearchResultSelected()
                                                            currentPage = SettingsPage.WIDGETS
                                                        }
                                                    )
                                                    "share" -> SettingItem(
                                                        iconRes = R.drawable.ic_settings_share,
                                                        iconBgColor = IosBlue,
                                                        title = "Share Timetable",
                                                        statusValue = "Data & Backup",
                                                        onClick = {
                                                            onSearchResultSelected()
                                                            showShareDialog = true
                                                        }
                                                    )
                                                    "import" -> SettingItem(
                                                        iconRes = R.drawable.ic_settings_import,
                                                        iconBgColor = IosGreen,
                                                        title = "Import Timetable",
                                                        statusValue = "Data & Backup",
                                                        onClick = {
                                                            onSearchResultSelected()
                                                            showImportDialog = true
                                                        }
                                                    )
                                                    "ics" -> SettingItem(
                                                        iconRes = R.drawable.ic_calendar,
                                                        iconBgColor = IosOrange,
                                                        title = "Export Calendar (.ics)",
                                                        statusValue = "Data & Backup",
                                                        onClick = {
                                                            onSearchResultSelected()
                                                            viewModel.exportIcsCalendar { icsText ->
                                                                shareFileHelper(context, "classflow_calendar.ics", icsText, "text/calendar")
                                                            }
                                                        }
                                                    )
                                                    "sample" -> SettingItem(
                                                        iconRes = R.drawable.ic_settings_add,
                                                        iconBgColor = IosTeal,
                                                        title = "Load Sample Data",
                                                        statusValue = "Data & Backup",
                                                        onClick = {
                                                            onSearchResultSelected()
                                                            showLoadDemoDialog = true
                                                        }
                                                    )
                                                    "clear" -> SettingItem(
                                                        iconRes = R.drawable.ic_settings_trash,
                                                        iconBgColor = IosRed,
                                                        title = "Clear All Data",
                                                        statusValue = "Data & Backup",
                                                        isDestructive = true,
                                                        onClick = {
                                                            onSearchResultSelected()
                                                            showClearDataDialog = true
                                                        }
                                                    )
                                                    "help" -> SettingItem(
                                                        iconRes = R.drawable.ic_settings_help,
                                                        iconBgColor = IosOrange,
                                                        title = "Help & User Guide",
                                                        statusValue = "Support",
                                                        onClick = {
                                                            onSearchResultSelected()
                                                            onNavigateToHelp()
                                                        }
                                                    )
                                                    "licenses" -> SettingItem(
                                                        iconRes = R.drawable.ic_settings_licenses,
                                                        iconBgColor = IosBlue,
                                                        title = "Open Source Licenses",
                                                        statusValue = "About",
                                                        onClick = {
                                                            onSearchResultSelected()
                                                            currentPage = SettingsPage.LICENSES
                                                        }
                                                    )
                                                    "privacy" -> SettingItem(
                                                        iconRes = R.drawable.ic_settings_shield,
                                                        iconBgColor = IosGreen,
                                                        title = "Privacy Policy",
                                                        statusValue = "About",
                                                        onClick = {
                                                            onSearchResultSelected()
                                                            currentPage = SettingsPage.PRIVACY
                                                        }
                                                    )
                                                    "about" -> SettingItem(
                                                        iconRes = R.drawable.ic_settings_about,
                                                        iconBgColor = IosIndigo,
                                                        title = "About ClassFlow",
                                                        statusValue = "v2.5.9",
                                                        onClick = {
                                                            onSearchResultSelected()
                                                            onNavigateToAbout()
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Cupertino Top App Bar pinned overlay
                    SettingsCupertinoTopAppBar(
                        scrollEdgeProgress = scrollEdgeProgress,
                        navTitleVisible = navTitleVisible,
                        backdrop = combinedSettingsBackdrop,
                        modifier = Modifier.align(Alignment.TopCenter)
                    )
                }
            }

            SettingsPage.NOTIFICATIONS -> {
                val systemAlertsEnabled = remember(currentPage) {
                    NotificationManagerCompat.from(context).areNotificationsEnabled()
                }
                val currentClassLabel = classBufferOptions.find { it.first == classReminderBuffer }?.second ?: "${classReminderBuffer}m before"
                val currentTaskLabel = taskBufferOptions.find { it.first == taskReminderBuffer }?.second ?: "${taskReminderBuffer}m before"

                Box(modifier = Modifier.fillMaxSize()) {
                    LazyColumn(
                        modifier = modifier
                            .fillMaxSize()
                            .layerBackdrop(settingsContentBackdrop)
                            .haze(localHazeState),
                        contentPadding = PaddingValues(
                            top = statusBarHeight + 58.dp,
                            bottom = 130.dp,
                            start = 16.dp,
                            end = 16.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        // 1. Permission Status Banner (1:1 iOS NotificationsSettingsView)
                        item {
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
                                            .background(if (systemAlertsEnabled) IosGreen else IosRed),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = if (systemAlertsEnabled) Icons.Default.CheckCircle else Icons.Default.Warning,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = if (systemAlertsEnabled) "Alerts Authorized" else "Notifications Disabled",
                                            color = TextPrimary,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = if (systemAlertsEnabled) "Scheduled alarms active for classes, tasks & exams" else "Allow alerts in Android Settings so ClassFlow can notify you.",
                                            color = TextSecondary,
                                            fontSize = 12.sp
                                        )
                                    }
                                    if (systemAlertsEnabled) {
                                        Box(
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(IosGreen.copy(alpha = 0.16f))
                                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                        ) {
                                            Text("ACTIVE", color = IosGreen, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                        }
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(IosRed)
                                                .clickable {
                                                    try {
                                                        context.startActivity(
                                                            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                                                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                                            }
                                                        )
                                                    } catch (_: Exception) {}
                                                }
                                                .padding(horizontal = 12.dp, vertical = 6.dp)
                                        ) {
                                            Text("Settings", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }

                        // 2. Class Reminders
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
                                            onCheckedChange = { viewModel.setNotificationsEnabled(it) },
                                            backdrop = screenBackdrop,
                                            activeColor = if (ThemeState.isDark) Color(0xFF0A84FF) else Color(0xFF007AFF)
                                        )
                                    }
                                )
                                if (notificationsEnabled) {
                                    IosSettingDivider()
                                    SettingItem(
                                        icon = Icons.Default.Schedule,
                                        iconBgColor = IosBlue,
                                        title = "Reminder Buffer",
                                        showChevron = false,
                                        trailingContent = {
                                            LiquidPillButton(
                                                text = currentClassLabel,
                                                onClick = {
                                                    isClassPickerActive = true
                                                    showClassPickerSheet = true
                                                },
                                                onPositioned = { rect -> classPillBounds = rect },
                                                isVisible = !showClassPickerSheet && !isClassPickerActive,
                                                backdrop = screenBackdrop
                                            )
                                        }
                                    )
                                }
                            }
                        }

                        // 3. Tasks & Exams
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
                                            onCheckedChange = { viewModel.setTaskReminderEnabled(it) },
                                            backdrop = screenBackdrop,
                                            activeColor = if (ThemeState.isDark) Color(0xFF0A84FF) else Color(0xFF007AFF)
                                        )
                                    }
                                )
                                if (taskReminderEnabled) {
                                    IosSettingDivider()
                                    SettingItem(
                                        icon = Icons.Default.AccessTime,
                                        iconBgColor = IosOrange,
                                        title = "Task Lead Time",
                                        showChevron = false,
                                        trailingContent = {
                                            LiquidPillButton(
                                                text = currentTaskLabel,
                                                onClick = {
                                                    isTaskPickerActive = true
                                                    showTaskPickerSheet = true
                                                },
                                                onPositioned = { rect -> taskPillBounds = rect },
                                                isVisible = !showTaskPickerSheet && !isTaskPickerActive,
                                                backdrop = screenBackdrop
                                            )
                                        }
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
                                            onCheckedChange = { viewModel.setExamReminderEnabled(it) },
                                            backdrop = screenBackdrop,
                                            activeColor = if (ThemeState.isDark) Color(0xFF0A84FF) else Color(0xFF007AFF)
                                        )
                                    }
                                )
                            }
                            SettingSectionFooter("Classes on holiday dates, cancelled classes, and shifted-away slots automatically skip reminders.")
                        }
                    }

                    IosSubPageHeader(
                        title = "Notifications",
                        onBack = { currentPage = SettingsPage.MAIN },
                        backdrop = combinedSettingsBackdrop
                    )
                }
            }

            SettingsPage.APPEARANCE -> {
                Box(modifier = Modifier.fillMaxSize()) {
                    LazyColumn(
                        modifier = modifier
                            .fillMaxSize()
                            .layerBackdrop(settingsContentBackdrop)
                            .haze(localHazeState),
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

                        item {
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
                                            .background(IosBlue),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Default.AutoAwesome, null, tint = Color.White, modifier = Modifier.size(16.dp))
                                    }
                                    Text(
                                        text = "Liquid Glass surfaces automatically adapt blur vibrancy, specular highlights, and text contrast between Light and Dark themes.",
                                        color = TextSecondary,
                                        fontSize = 13.sp,
                                        lineHeight = 18.sp
                                    )
                                }
                            }
                        }
                    }

                    IosSubPageHeader(
                        title = "Appearance",
                        onBack = { currentPage = SettingsPage.MAIN },
                        backdrop = combinedSettingsBackdrop
                    )
                }
            }

            SettingsPage.WIDGETS -> {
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

                Box(modifier = Modifier.fillMaxSize()) {
                    LazyColumn(
                        modifier = modifier
                            .fillMaxSize()
                            .layerBackdrop(settingsContentBackdrop)
                            .haze(localHazeState),
                        contentPadding = PaddingValues(
                            top = statusBarHeight + 58.dp,
                            bottom = 130.dp,
                            start = 16.dp,
                            end = 16.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        // Top Widget Sync Card (1:1 iOS WidgetsSettingsView)
                        item {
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
                                                try {
                                                    val mgr = AppWidgetManager.getInstance(context)
                                                    val clsIds = mgr.getAppWidgetIds(ComponentName(context, ClassesWidgetReceiver::class.java))
                                                    if (clsIds.isNotEmpty()) {
                                                        context.sendBroadcast(
                                                            Intent(AppWidgetManager.ACTION_APPWIDGET_UPDATE).apply {
                                                                component = ComponentName(context, ClassesWidgetReceiver::class.java)
                                                                putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, clsIds)
                                                            }
                                                        )
                                                    }
                                                    val tskIds = mgr.getAppWidgetIds(ComponentName(context, TasksWidgetReceiver::class.java))
                                                    if (tskIds.isNotEmpty()) {
                                                        context.sendBroadcast(
                                                            Intent(AppWidgetManager.ACTION_APPWIDGET_UPDATE).apply {
                                                                component = ComponentName(context, TasksWidgetReceiver::class.java)
                                                                putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, tskIds)
                                                            }
                                                        )
                                                    }
                                                } catch (_: Exception) {}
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
                                        backdrop = combinedSettingsBackdrop.toLiquidGlassBackdrop(),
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
                        onBack = { currentPage = SettingsPage.MAIN },
                        backdrop = combinedSettingsBackdrop
                    )
                }
            }

            SettingsPage.LICENSES -> {
                Box(modifier = Modifier.fillMaxSize()) {
                    LazyColumn(
                        modifier = modifier
                            .fillMaxSize()
                            .layerBackdrop(settingsContentBackdrop)
                            .haze(localHazeState),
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
                                        text = "• Jetpack Compose & Material 3 (Apache 2.0)\n• Kotlin Coroutines & Flow (Apache 2.0)\n• Dagger Hilt Dependency Injection (Apache 2.0)\n• AndroidX Room & SQLite Engine (Apache 2.0)\n• AndroidX Glance Home Screen Widgets (Apache 2.0)\n• ZXing QR Code & ML Kit Scanning (Apache 2.0)\n• Google Generative AI SDK for Gemini (Apache 2.0)\n• Haze Blur Engine & RFC 5545 (.ics) Export",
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
                        onBack = { currentPage = SettingsPage.MAIN },
                        backdrop = combinedSettingsBackdrop
                    )
                }
            }

            SettingsPage.PRIVACY -> {
                Box(modifier = Modifier.fillMaxSize()) {
                    LazyColumn(
                        modifier = modifier
                            .fillMaxSize()
                            .layerBackdrop(settingsContentBackdrop)
                            .haze(localHazeState),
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
                        onBack = { currentPage = SettingsPage.MAIN },
                        backdrop = combinedSettingsBackdrop
                    )
                }
            }
        }
    }

    val liquidSettingsBackdrop = remember(combinedSettingsBackdrop) { combinedSettingsBackdrop.toLiquidGlassBackdrop() }
    CompositionLocalProvider(
        LocalBackdrop provides combinedSettingsBackdrop,
        LocalLiquidGlassBackdrop provides liquidSettingsBackdrop
    ) {
        // Gemini Settings Dialog
        GeminiSettingsDialog(
        visible = showGeminiDialog,
        currentKey = geminiApiKey,
        currentModel = geminiModel,
        onTestConnection = viewModel::testGeminiConnection,
        onSave = { key, model ->
            viewModel.setGeminiApiKey(key)
            viewModel.setGeminiModel(model)
        },
        onDismiss = { showGeminiDialog = false }
    )

    // Add Semester Dialog (Shared Liquid Glass Dialog)
    AddSemesterLiquidDialog(
        visible = showAddDialog,
        onDismissRequest = { showAddDialog = false },
        onCreateSemester = { name, startDate, endDate ->
            viewModel.addSemester(name, startDate, endDate)
        },
        onSaveSemester = { name, startDate, endDate, isActive ->
            viewModel.addSemester(name, startDate, endDate, isActive)
        }
    )

    if (showHolidayManagerDialog) {
        AddHolidayLiquidDialog(
            visible = true,
            holidays = holidays,
            onDismissRequest = { showHolidayManagerDialog = false },
            onAddHoliday = { date, reason, isAcademic ->
                viewModel.addHoliday(date, reason, isAcademic)
            },
            onUpdateHoliday = { holiday ->
                viewModel.addHoliday(holiday.date, holiday.reason, holiday.isAcademic)
            },
            onRemoveHoliday = { holiday ->
                viewModel.removeHoliday(holiday)
            },
            backdrop = combinedSettingsBackdrop
        )
    }

    if (showLoadDemoDialog) {
        LiquidDeleteConfirmationDialog(
            title = "Load Sample Data?",
            message = "This will populate sample courses, weekly classes, tasks, exams, and holidays for testing.",
            confirmLabel = "Load Sample Data",
            isDestructive = false,
            onConfirm = {
                viewModel.seedDemoData()
                Toast.makeText(context, "Sample timetable loaded!", Toast.LENGTH_SHORT).show()
            },
            onDismiss = { showLoadDemoDialog = false }
        )
    }

    // Edit Semester Dialog
    LiquidDialog(
        visible = showEditSemesterDialog && selectedSemesterToEdit != null,
        onDismissRequest = { showEditSemesterDialog = false },
        title = "Edit Semester"
    ) {
        if (selectedSemesterToEdit != null) {
            var showStartDatePicker by remember { mutableStateOf(false) }
            var showEndDatePicker by remember { mutableStateOf(false) }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    AppTextField(
                        value = editSemesterName,
                        onValueChange = { editSemesterName = it },
                        placeholder = { Text("Semester Name (e.g. Fall 2026)") },
                        modifier = Modifier.fillMaxWidth(),
                        focusedBorderColor = NeonBlue
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        // Start Date
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Start Date", color = TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(44.dp)
                                    .clip(CircleShape)
                                    .background(CardBackground.copy(alpha = 0.5f), CircleShape)
                                    .border(1.dp, FrostedGlassBorder.copy(alpha = 0.3f), CircleShape)
                                    .clickable { 
                                        showStartDatePicker = !showStartDatePicker
                                        showEndDatePicker = false
                                    }
                                    .padding(horizontal = 14.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (editSemesterStartDate.isEmpty()) "Select Date" else editSemesterStartDate,
                                        color = if (editSemesterStartDate.isEmpty()) TextSecondary else TextPrimary,
                                        fontSize = 13.5.sp
                                    )
                                    Icon(
                                        painter = painterResource(R.drawable.ic_calendar),
                                        contentDescription = null,
                                        tint = TextSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }

                        // End Date
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("End Date", color = TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(44.dp)
                                    .clip(CircleShape)
                                    .background(CardBackground.copy(alpha = 0.5f), CircleShape)
                                    .border(1.dp, FrostedGlassBorder.copy(alpha = 0.3f), CircleShape)
                                    .clickable { 
                                        showEndDatePicker = !showEndDatePicker
                                        showStartDatePicker = false
                                    }
                                    .padding(horizontal = 14.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (editSemesterEndDate.isEmpty()) "Select Date" else editSemesterEndDate,
                                        color = if (editSemesterEndDate.isEmpty()) TextSecondary else TextPrimary,
                                        fontSize = 13.5.sp
                                    )
                                    Icon(
                                        painter = painterResource(R.drawable.ic_calendar),
                                        contentDescription = null,
                                        tint = TextSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Start Date Picker (Inline full width)
                    AnimatedVisibility(
                        visible = showStartDatePicker,
                        enter = expandVertically(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) + fadeIn(animationSpec = tween(250)),
                        exit = shrinkVertically(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) + fadeOut(animationSpec = tween(200))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(32.dp))
                                .background(
                                    brush = Brush.verticalGradient(
                                        colors = listOf(
                                            CardBackground.copy(alpha = if (ThemeState.isDark) 0.55f else 0.35f),
                                            CardBackground.copy(alpha = if (ThemeState.isDark) 0.35f else 0.20f)
                                        )
                                    ),
                                    shape = RoundedCornerShape(32.dp)
                                )
                                .border(
                                    width = 1.dp,
                                    brush = Brush.verticalGradient(
                                        colors = listOf(
                                            Color.White.copy(alpha = 0.28f),
                                            WaterBlue.copy(alpha = 0.18f)
                                        )
                                    ),
                                    shape = RoundedCornerShape(32.dp)
                                )
                                .padding(vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            val currentLocalDate = try {
                                LocalDate.parse(editSemesterStartDate)
                            } catch (e: Exception) {
                                LocalDate.now()
                            }
                            WheelDatePickerInline(
                                initialDate = currentLocalDate,
                                onDateChanged = { date ->
                                    editSemesterStartDate = date.format(DateTimeFormatter.ofPattern("yyyy-MM-dd"))
                                }
                            )
                        }
                    }

                    // End Date Picker (Inline full width)
                    AnimatedVisibility(
                        visible = showEndDatePicker,
                        enter = expandVertically(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) + fadeIn(animationSpec = tween(250)),
                        exit = shrinkVertically(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) + fadeOut(animationSpec = tween(200))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(32.dp))
                                .background(
                                    brush = Brush.verticalGradient(
                                        colors = listOf(
                                            CardBackground.copy(alpha = if (ThemeState.isDark) 0.55f else 0.35f),
                                            CardBackground.copy(alpha = if (ThemeState.isDark) 0.35f else 0.20f)
                                        )
                                    ),
                                    shape = RoundedCornerShape(32.dp)
                                )
                                .border(
                                    width = 1.dp,
                                    brush = Brush.verticalGradient(
                                        colors = listOf(
                                            Color.White.copy(alpha = 0.28f),
                                            WaterBlue.copy(alpha = 0.18f)
                                        )
                                    ),
                                    shape = RoundedCornerShape(32.dp)
                                )
                                .padding(vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            val currentLocalDate = try {
                                LocalDate.parse(editSemesterEndDate)
                            } catch (e: Exception) {
                                LocalDate.now().plusMonths(4)
                            }
                            WheelDatePickerInline(
                                initialDate = currentLocalDate,
                                onDateChanged = { date ->
                                    editSemesterEndDate = date.format(DateTimeFormatter.ofPattern("yyyy-MM-dd"))
                                }
                            )
                        }
                    }
                }

                // Save Changes Action Buttons with Transparent Liquid Glass
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LiquidDialogButton(
                        text = "Cancel",
                        onClick = { showEditSemesterDialog = false },
                        modifier = Modifier.weight(1f)
                    )
                    LiquidDialogButton(
                        onClick = {
                            if (editSemesterName.isNotEmpty() && editSemesterStartDate.isNotEmpty() && editSemesterEndDate.isNotEmpty()) {
                                val updated = selectedSemesterToEdit!!.copy(
                                    name = editSemesterName,
                                    startDate = editSemesterStartDate,
                                    endDate = editSemesterEndDate
                                )
                                viewModel.updateSemester(updated)
                                showEditSemesterDialog = false
                            }
                        },
                        modifier = Modifier.weight(1.3f),
                        accentColor = NeonPurple,
                        isPrimary = true
                    ) {
                        Icon(Icons.Default.Check, null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Save Changes",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    }
                }
            }
        }
    }

    // Delete Semester Confirmation Alert
    if (showDeleteSemesterWarning && selectedSemesterToDelete != null) {
        val sem = selectedSemesterToDelete!!
        LiquidDeleteConfirmationDialog(
            title = "Delete Semester?",
            message = "Are you sure you want to delete \"${sem.name}\"? This will permanently remove all courses, schedule slots, exams, and attendance records associated with this semester.",
            confirmLabel = "Delete",
            onConfirm = { viewModel.deleteSemester(sem) },
            onDismiss = { showDeleteSemesterWarning = false }
        )
    }

    // Semester Selection Dialog
    LiquidDialog(
        visible = showSemesterSelectDialog,
        onDismissRequest = { showSemesterSelectDialog = false },
        title = "Select Current Semester"
    ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {

                HorizontalDivider(color = CardBackground.copy(alpha = 0.20f))

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 300.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(semesters) { semester ->
                        val isActive = semester.id == activeSemester?.id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(32.dp))
                                .background(
                                    if (isActive) NeonBlue.copy(alpha = 0.12f) else CardBackground.copy(alpha = 0.5f)
                                )
                                .border(
                                    width = if (isActive) 1.5.dp else 1.dp,
                                    color = if (isActive) NeonBlue.copy(alpha = 0.50f) else FrostedGlassBorder.copy(alpha = 0.15f),
                                    shape = RoundedCornerShape(32.dp)
                                )
                                .clickable {
                                    viewModel.setActiveSemester(semester.id)
                                    showSemesterSelectDialog = false
                                }
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Left side: Semester info
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = semester.name,
                                        color = TextPrimary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp
                                    )
                                    if (isActive) {
                                        Box(
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(NeonGreen.copy(alpha = 0.15f))
                                                .border(0.8.dp, NeonGreen.copy(alpha = 0.40f), CircleShape)
                                                .padding(horizontal = 8.dp, vertical = 2.dp)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(5.dp)
                                                        .clip(CircleShape)
                                                        .background(NeonGreen)
                                                )
                                                Text(
                                                    text = "Active",
                                                    color = NeonGreen,
                                                    fontSize = 10.5.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    }
                                }

                                val dateInfo = if (semester.startDate.isNotEmpty() && semester.endDate.isNotEmpty()) {
                                    "${semester.startDate} to ${semester.endDate}"
                                } else "No date range"
                                Text(
                                    text = dateInfo,
                                    color = TextSecondary,
                                    fontSize = 12.sp,
                                    modifier = Modifier.padding(top = 2.dp)
                                )
                            }

                            // Right side action buttons with authentic liquid glass
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                LiquidIconButton(
                                    onClick = {
                                        selectedSemesterToEdit = semester
                                        editSemesterName = semester.name
                                        editSemesterStartDate = semester.startDate
                                        editSemesterEndDate = semester.endDate
                                        showEditSemesterDialog = true
                                        showSemesterSelectDialog = false
                                    },
                                    icon = Icons.Default.Edit,
                                    size = 32.dp,
                                    iconSize = 15.dp,
                                    tint = NeonPurple,
                                    accentColor = NeonPurple,
                                    contentDescription = "Edit Semester"
                                )

                                LiquidIconButton(
                                    onClick = {
                                        selectedSemesterToDelete = semester
                                        showDeleteSemesterWarning = true
                                        showSemesterSelectDialog = false
                                    },
                                    icon = Icons.Default.Delete,
                                    size = 32.dp,
                                    iconSize = 15.dp,
                                    tint = WarnSalmon,
                                    accentColor = WarnSalmon,
                                    contentDescription = "Delete Semester"
                                )
                            }
                    }
                }
            }
        }
    }

    // Clear Data Confirmation Alert
    if (showClearDataDialog) {
        LiquidDeleteConfirmationDialog(
            title = "Clear All Data?",
            message = "This will permanently delete all semesters, courses, schedules, tasks, exams, and holidays. This action cannot be undone.",
            confirmLabel = "Delete All",
            onConfirm = { viewModel.clearAllData() },
            onDismiss = { showClearDataDialog = false }
        )
    }
    // Unified Share Timetable Dialog
    LiquidDialog(
        visible = showShareDialog,
        onDismissRequest = { showShareDialog = false },
        title = "Share Timetable"
    ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val btnTextColor = if (ThemeState.isDark) Color.White else Color.Black

                Text("Choose how you want to share your timetable:", color = TextSecondary, fontSize = 13.sp)
                
                // Share via QR Code Capsule Button
                LiquidButton(
                    onClick = {
                        viewModel.generateQRSharingPayload { payload ->
                            val qrBmp = generateQrCodeBitmapHelper(payload)
                            if (qrBmp != null) {
                                qrBitmap = qrBmp
                                showShareDialog = false
                                showQrCodeDisplay = true
                            } else {
                                Toast.makeText(context, "Timetable too large for QR Code. Exporting as file...", Toast.LENGTH_LONG).show()
                                viewModel.exportBackup { backupJson ->
                                    shareFileHelper(context, "classflow_timetable.json", backupJson, "application/json")
                                }
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    accentColor = NeonBlue,
                    cornerRadius = 24.dp
                ) {
                    Row(
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.QrCode, null, tint = btnTextColor)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Display Share QR Code", color = btnTextColor, fontWeight = FontWeight.Bold)
                    }
                }

                // Share JSON File Capsule Button
                LiquidButton(
                    onClick = {
                        viewModel.exportBackup { json ->
                            showShareDialog = false
                            shareFileHelper(context, "classflow_backup.json", json, "application/json")
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    accentColor = NeonGreen,
                    cornerRadius = 24.dp
                ) {
                    Row(
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.FolderOpen, null, tint = btnTextColor)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Export Timetable File", color = btnTextColor, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

    // Unified Import Timetable Dialog (used by search shortcut) + Paste Backup Dialog
    LiquidDialog(
        visible = showPasteBackupDialog,
        onDismissRequest = { showPasteBackupDialog = false },
        title = "Import Timetable Backup"
    ) {
        var pastedPayload by remember(showPasteBackupDialog) { mutableStateOf("") }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Paste a ClassFlow exported JSON or CF1 backup string to restore your schedule.",
                color = TextSecondary,
                fontSize = 13.sp
            )
            AppTextField(
                value = pastedPayload,
                onValueChange = { pastedPayload = it },
                placeholder = { Text("Paste JSON or CF1 payload here", fontSize = 13.sp) },
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LiquidDialogButton(
                    text = "Cancel",
                    onClick = { showPasteBackupDialog = false },
                    modifier = Modifier.weight(1f)
                )
                LiquidDialogButton(
                    text = "Import",
                    onClick = {
                        viewModel.restoreBackup(pastedPayload) { success ->
                            Toast.makeText(
                                context,
                                if (success) "Backup imported successfully." else "Invalid JSON or CF1 payload.",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                        showPasteBackupDialog = false
                    },
                    isPrimary = true,
                    accentColor = IosGreen,
                    enabled = pastedPayload.isNotBlank(),
                    modifier = Modifier.weight(1.2f)
                )
            }
        }
    }

    LiquidDialog(
        visible = showImportDialog,
        onDismissRequest = { showImportDialog = false },
        title = "Import Timetable"
    ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val btnTextColor = if (ThemeState.isDark) Color.White else Color.Black

                Text("Choose how you want to import the schedule:", color = TextSecondary, fontSize = 13.sp)
                
                // Scan QR with Camera Capsule Button
                LiquidButton(
                    onClick = {
                        showImportDialog = false
                        liveScanner.startScan()
                            .addOnSuccessListener { barcode: Barcode ->
                                val payload = barcode.rawValue
                                if (!payload.isNullOrEmpty()) {
                                    viewModel.restoreBackup(payload) { success ->
                                        val msg = if (success) "Classmate timetable imported successfully!" else "Invalid QR code timetable data."
                                        Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                    }
                                }
                            }
                            .addOnFailureListener { _ ->
                                Toast.makeText(context, "Scanning failed or cancelled.", Toast.LENGTH_SHORT).show()
                            }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    accentColor = NeonBlue,
                    cornerRadius = 24.dp
                ) {
                    Row(
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.CameraAlt, null, tint = btnTextColor)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Scan QR with Camera", color = btnTextColor, fontWeight = FontWeight.Bold)
                    }
                }

                // Scan QR Screenshot Capsule Button
                LiquidButton(
                    onClick = {
                        showImportDialog = false
                        qrImagePickerLauncher.launch("image/*")
                    },
                    modifier = Modifier.fillMaxWidth(),
                    accentColor = NeonBlue.copy(alpha = 0.85f),
                    cornerRadius = 24.dp
                ) {
                    Row(
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.QrCodeScanner, null, tint = btnTextColor)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Scan QR from Screenshot", color = btnTextColor, fontWeight = FontWeight.Bold)
                    }
                }

                // Import JSON File Capsule Button
                LiquidButton(
                    onClick = {
                        showImportDialog = false
                        jsonFilePickerLauncher.launch("application/json")
                    },
                    modifier = Modifier.fillMaxWidth(),
                    accentColor = NeonGreen,
                    cornerRadius = 24.dp
                ) {
                    Row(
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.FolderOpen, null, tint = btnTextColor)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Select JSON Backup File", color = btnTextColor, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

    // QR Code Display Modal
    LiquidDialog(
        visible = showQrCodeDisplay && qrBitmap != null,
        onDismissRequest = { showQrCodeDisplay = false },
        title = "Semester QR Code"
    ) {
             Column(
                 modifier = Modifier
                     .fillMaxWidth()
                     .padding(horizontal = 16.dp, vertical = 6.dp),
                 verticalArrangement = Arrangement.spacedBy(12.dp),
                 horizontalAlignment = Alignment.CenterHorizontally
             ) {
                Text(
                    text = "Let classmates scan this QR code or take a screenshot to clone your timetable schedule.",
                    color = TextSecondary,
                    fontSize = 12.5.sp
                )

                // High Quality Framed QR Card Container (Maximally sized for effortless scanning)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 2.dp)
                        .aspectRatio(1f)
                        .background(Color.White, RoundedCornerShape(24.dp))
                        .border(1.5.dp, NeonBlue.copy(alpha = 0.35f), RoundedCornerShape(24.dp))
                        .padding(8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        bitmap = qrBitmap!!.asImageBitmap(),
                        contentDescription = "QR Code",
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(NeonBlue.copy(alpha = 0.15f))
                        .border(1.dp, NeonBlue.copy(alpha = 0.35f), CircleShape)
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Default.Lock, null, tint = NeonBlue, modifier = Modifier.size(12.dp))
                        Text("Encrypted Schedule Data", color = NeonBlue, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }


    // Do Not Disturb Permission Explanation Dialog for Study Mode
    LiquidDialog(
        visible = showDndPermissionDialog,
        onDismissRequest = { showDndPermissionDialog = false },
        title = "Do Not Disturb Access"
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                "Study Mode needs permission to adjust Do Not Disturb settings. This allows ClassFlow to set your phone to vibrate automatically when classes start, and restore your ringer settings when classes end.",
                color = TextPrimary,
                fontSize = 14.sp
            )
            
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp)
                    .height(46.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LiquidDialogButton(
                    text = "Cancel",
                    onClick = { showDndPermissionDialog = false },
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
                LiquidDialogButton(
                    text = "Grant Access",
                    onClick = {
                        showDndPermissionDialog = false
                        try {
                            val dndIntent = Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
                            context.startActivity(dndIntent)
                        } catch (e: Exception) {
                            Toast.makeText(context, "Could not open DND settings screen", Toast.LENGTH_SHORT).show()
                        }
                    },
                    isPrimary = true,
                    accentColor = NeonBlue,
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
            }
        }
    }
    val classPillText = when(classReminderBuffer) {
        60 -> "1h"
        else -> "${classReminderBuffer}m"
    }
    val taskPillText = when(taskReminderBuffer) {
        60 -> "1h"
        120 -> "2h"
        240 -> "4h"
        else -> "${taskReminderBuffer}m"
    }

    LiquidContextMenu(
        visible = showClassPickerSheet,
        onDismissRequest = { showClassPickerSheet = false },
        onDismissFinished = { isClassPickerActive = false },
        originLabel = classPillText,
        accentColor = NeonBlue,
        width = 180.dp,
        items = listOf(
            5 to "5 minutes before",
            10 to "10 minutes before",
            15 to "15 minutes before",
            30 to "30 minutes before",
            60 to "1 hour before"
        ),
        selectedItem = classReminderBuffer,
        anchorBounds = classPillBounds,
        backdrop = combinedSettingsBackdrop,
        onItemSelected = {
            viewModel.setClassReminderBuffer(it)
            showClassPickerSheet = false
        }
    )

    LiquidContextMenu(
        visible = showTaskPickerSheet,
        onDismissRequest = { showTaskPickerSheet = false },
        onDismissFinished = { isTaskPickerActive = false },
        originLabel = taskPillText,
        accentColor = NeonGreen,
        width = 180.dp,
        items = listOf(
            10 to "10 minutes before",
            30 to "30 minutes before",
            60 to "1 hour before",
            120 to "2 hours before",
            240 to "4 hours before"
        ),
        selectedItem = taskReminderBuffer,
        anchorBounds = taskPillBounds,
        backdrop = combinedSettingsBackdrop,
        onItemSelected = {
            viewModel.setTaskReminderBuffer(it)
            showTaskPickerSheet = false
        }
    )
    }
}

// File Sharing Helper
private fun shareFileHelper(context: Context, filename: String, content: String, mimeType: String) {
    try {
        val file = File(context.cacheDir, filename)
        file.writeText(content)
        val fileUri: Uri = FileProvider.getUriForFile(
            context,
            "com.anish18.classflow.fileprovider",
            file
        )
        val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(android.content.Intent.EXTRA_STREAM, fileUri)
            addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = android.content.Intent.createChooser(intent, "Share $filename").apply {
            addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(chooser)
    } catch (e: Exception) {
        e.printStackTrace()
        Toast.makeText(context, "Error sharing file: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
    }
}

// QR Code Bitmap Generation Helper (High Resolution 1024x1024, Edge-to-Edge)
private fun generateQrCodeBitmapHelper(content: String): Bitmap? {
    return try {
        val size = 1024
        val hints = java.util.EnumMap<com.google.zxing.EncodeHintType, Any>(com.google.zxing.EncodeHintType::class.java).apply {
            put(com.google.zxing.EncodeHintType.MARGIN, 0)
            put(com.google.zxing.EncodeHintType.CHARACTER_SET, "UTF-8")
            put(com.google.zxing.EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M)
        }
        val bitMatrix = MultiFormatWriter().encode(content, BarcodeFormat.QR_CODE, size, size, hints)
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        for (x in 0 until size) {
            for (y in 0 until size) {
                bitmap.setPixel(x, y, if (bitMatrix.get(x, y)) AndroidColor.BLACK else AndroidColor.WHITE)
            }
        }
        bitmap
    } catch (e: Exception) {
        e.printStackTrace()
        null
    }
}

// Multi-Pass ZXing Fallback for Screenshot Decodes
private fun decodeWithZxingFallback(
    bitmap: Bitmap,
    context: Context,
    viewModel: SettingsViewModel
) {
    try {
        val width = bitmap.width
        val height = bitmap.height
        val pixels = IntArray(width * height)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)

        val hints = java.util.EnumMap<DecodeHintType, Any>(DecodeHintType::class.java).apply {
            put(DecodeHintType.TRY_HARDER, true)
            put(DecodeHintType.POSSIBLE_FORMATS, listOf(BarcodeFormat.QR_CODE))
            put(DecodeHintType.CHARACTER_SET, "UTF-8")
        }

        val source = RGBLuminanceSource(width, height, pixels)
        val reader = MultiFormatReader()

        var resultText: String? = null

        // Pass 1: HybridBinarizer
        try {
            val binaryBitmap = BinaryBitmap(HybridBinarizer(source))
            resultText = reader.decode(binaryBitmap, hints)?.text
        } catch (e: Exception) {
            // Pass 2: GlobalHistogramBinarizer
            try {
                val binaryBitmap = BinaryBitmap(GlobalHistogramBinarizer(source))
                resultText = reader.decode(binaryBitmap, hints)?.text
            } catch (e2: Exception) {
                // Pass 3: Inverted Luminance
                try {
                    val invertedSource = source.invert()
                    val binaryBitmap = BinaryBitmap(HybridBinarizer(invertedSource))
                    resultText = reader.decode(binaryBitmap, hints)?.text
                } catch (e3: Exception) {
                    // Pass 4: Center crop 80%
                    try {
                        val cropX = (width * 0.1).toInt()
                        val cropY = (height * 0.1).toInt()
                        val cropW = (width * 0.8).toInt()
                        val cropH = (height * 0.8).toInt()
                        val croppedSource = source.crop(cropX, cropY, cropW, cropH)
                        val binaryBitmap = BinaryBitmap(HybridBinarizer(croppedSource))
                        resultText = reader.decode(binaryBitmap, hints)?.text
                    } catch (e4: Exception) {
                        // All passes failed
                    }
                }
            }
        }

        if (!resultText.isNullOrEmpty()) {
            viewModel.restoreBackup(resultText) { success ->
                val msg = if (success) "Classmate timetable imported successfully!" else "Invalid QR code timetable data."
                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
            }
        } else {
            Toast.makeText(context, "No valid QR code found in selected image.", Toast.LENGTH_LONG).show()
        }
    } catch (e: Exception) {
        e.printStackTrace()
        Toast.makeText(context, "No valid QR code found in selected image.", Toast.LENGTH_LONG).show()
    }
}

@Composable
fun SettingSectionHeader(title: String) {
    Text(
        text = title,
        color = if (ThemeState.isDark) Color(0xFF8E8E93) else Color(0xFF6D6D72),
        fontSize = 13.5.sp,
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(start = 14.dp, top = 6.dp, bottom = 6.dp)
    )
}

@Composable
fun SettingSectionFooter(text: String) {
    Text(
        text = text,
        color = if (ThemeState.isDark) Color(0xFF8E8E93) else Color(0xFF6D6D72),
        fontSize = 12.sp,
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Normal,
        lineHeight = 16.sp,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 6.dp)
    )
}

@Composable
fun IosSettingDivider() {
    val isDark = ThemeState.isDark
    HorizontalDivider(
        color = if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.08f),
        thickness = 0.5.dp,
        modifier = Modifier.padding(start = 56.dp, end = 0.dp)
    )
}

@Composable
fun LiquidSettingSectionCard(
    modifier: Modifier = Modifier,
    cornerRadius: androidx.compose.ui.unit.Dp = 18.dp,
    @Suppress("UNUSED_PARAMETER") backdrop: Backdrop = LocalBackdrop.current,
    content: @Composable ColumnScope.() -> Unit
) {
    val isDark = ThemeState.isDark
    val shape = remember(cornerRadius) { RoundedCornerShape(cornerRadius) }
    val surfaceColor = if (!isDark) Color.White else Color.White.copy(alpha = 0.065f)
    val cardBorderColor = if (isDark) Color.White.copy(alpha = 0.09f) else Color.Black.copy(alpha = 0.07f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(surfaceColor)
            .border(
                width = 0.75.dp,
                color = cardBorderColor,
                shape = shape
            )
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            content = content
        )
    }
}

@Composable
fun SettingItem(
    icon: ImageVector? = null,
    iconRes: Int? = null,
    iconTint: Color? = null,
    iconBgColor: Color? = null,
    customIcon: @Composable (() -> Unit)? = null,
    title: String,
    subtitle: String? = null,
    statusValue: String? = null,
    statusColor: Color = Color(0xFF8E8E93),
    isDestructive: Boolean = false,
    onClick: () -> Unit = {},
    showChevron: Boolean = true,
    shape: androidx.compose.ui.graphics.Shape = androidx.compose.ui.graphics.RectangleShape,
    trailingContent: @Composable (() -> Unit)? = null
) {
    val isDark = ThemeState.isDark
    val defaultIconTint = if (isDark) Color.White.copy(alpha = 0.90f) else Color(0xFF1C1C1E).copy(alpha = 0.85f)
    val resolvedIconTint = iconTint ?: defaultIconTint

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressBg = if (isPressed) {
        if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.06f)
    } else Color.Transparent

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(pressBg)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(
                horizontal = 14.dp,
                vertical = if (subtitle != null) 12.dp else 11.dp
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f, fill = false)
        ) {
            if (customIcon != null) {
                Box(
                    modifier = Modifier.size(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    customIcon()
                }
            } else if (iconBgColor != null) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            Brush.verticalGradient(
                                listOf(iconBgColor.copy(alpha = 0.88f), iconBgColor)
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (iconRes != null) {
                        Icon(
                            painter = painterResource(id = iconRes),
                            contentDescription = title,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    } else if (icon != null) {
                        Icon(
                            imageVector = icon,
                            contentDescription = title,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            } else {
                Box(
                    modifier = Modifier.size(28.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (iconRes != null) {
                        Icon(
                            painter = painterResource(id = iconRes),
                            contentDescription = title,
                            tint = resolvedIconTint,
                            modifier = Modifier.size(22.dp)
                        )
                    } else if (icon != null) {
                        Icon(
                            imageVector = icon,
                            contentDescription = title,
                            tint = resolvedIconTint,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = title,
                    color = if (isDestructive) Color(0xFFFF3B30) else TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = (-0.2).sp
                )
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        color = TextSecondary,
                        fontSize = 12.sp,
                        lineHeight = 15.sp
                    )
                }
            }
        }
        if (trailingContent != null) {
            trailingContent()
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (statusValue != null) {
                    Text(
                        text = statusValue,
                        color = statusColor,
                        fontSize = 14.sp,
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Medium
                    )
                }
                if (showChevron) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = if (isDark) Color(0x668E8E93) else Color(0x4D3C3C43),
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun IosSubPageHeader(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    backdrop: Backdrop = LocalBackdrop.current
) {
    CupertinoTopAppBar(
        title = title,
        scrollEdgeProgress = 0.72f,
        onBack = onBack,
        backdrop = backdrop,
        modifier = modifier
    )
}

@Composable
fun SettingsCupertinoTopAppBar(
    scrollEdgeProgress: Float,
    navTitleVisible: Boolean,
    backdrop: Backdrop,
    modifier: Modifier = Modifier
) {
    CupertinoTopAppBar(
        title = "Settings",
        scrollEdgeProgress = scrollEdgeProgress,
        navTitleVisible = navTitleVisible,
        backdrop = backdrop,
        modifier = modifier
    )
}

@Composable
fun SettingsCupertinoSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "Search"
) {
    val isDark = ThemeState.isDark
    val focusManager = LocalFocusManager.current
    var isFocused by remember { mutableStateOf(false) }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(38.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .clip(RoundedCornerShape(10.dp))
                .background(if (isDark) Color(0x3D767680) else Color(0x1F767680))
                .padding(horizontal = 8.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = "Search",
                    tint = if (isDark) Color(0xFF98989D) else Color(0xFF8E8E93),
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    textStyle = TextStyle(
                        color = TextPrimary,
                        fontSize = 17.sp,
                        fontFamily = InterFontFamily
                    ),
                    cursorBrush = SolidColor(if (isDark) Color(0xFF0A84FF) else Color(0xFF007AFF)),
                    modifier = Modifier
                        .weight(1f)
                        .onFocusChanged { isFocused = it.isFocused },
                    decorationBox = { innerTextField ->
                        if (value.isEmpty()) {
                            Text(
                                text = placeholder,
                                color = if (isDark) Color(0xFF98989D) else Color(0xFF8E8E93),
                                fontSize = 17.sp,
                                fontFamily = InterFontFamily
                            )
                        }
                        innerTextField()
                    }
                )
                if (value.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(if (isDark) Color(0xFF636366) else Color(0xFF8E8E93))
                            .clickable { onValueChange("") },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Clear",
                            tint = if (isDark) Color(0xFF1C1C1E) else Color.White,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = isFocused || value.isNotEmpty(),
            enter = expandHorizontally() + fadeIn(),
            exit = shrinkHorizontally() + fadeOut()
        ) {
            Text(
                text = "Cancel",
                color = if (isDark) Color(0xFF0A84FF) else Color(0xFF007AFF),
                fontSize = 17.sp,
                fontFamily = InterFontFamily,
                modifier = Modifier
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {
                            onValueChange("")
                            focusManager.clearFocus(force = true)
                        }
                    )
                    .padding(start = 10.dp, top = 4.dp, bottom = 4.dp)
            )
        }
    }
}

@Composable
fun AppearanceThemeSelector(
    isDark: Boolean,
    onSelectDark: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 14.dp, horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        AppearanceThemePreviewCard(
            title = "Light",
            isDarkPreview = false,
            isSelected = !isDark,
            onClick = { onSelectDark(false) },
            modifier = Modifier.weight(1f)
        )
        AppearanceThemePreviewCard(
            title = "Dark",
            isDarkPreview = true,
            isSelected = isDark,
            onClick = { onSelectDark(true) },
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun AppearanceThemePreviewCard(
    title: String,
    isDarkPreview: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeBlue = Color(0xFF007AFF)
    val inkColor = if (isDarkPreview) Color.White else Color.Black
    val cardBg = if (isDarkPreview) Color(0xFF14171F) else Color(0xFFF5F5FA)
    val miniCard1Bg = if (isDarkPreview) Color.White.copy(alpha = 0.11f) else Color.White
    val miniCard2Bg = if (isDarkPreview) Color.White.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.90f)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clickable(onClick = onClick)
            .padding(4.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(144.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(cardBg)
                .border(
                    width = if (isSelected) 2.5.dp else 1.dp,
                    color = if (isSelected) activeBlue else Color(0x478E8E93),
                    shape = RoundedCornerShape(16.dp)
                )
                .padding(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .width(40.dp)
                            .height(6.dp)
                            .clip(CircleShape)
                            .background(inkColor.copy(alpha = 0.75f))
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(activeBlue)
                    )
                }

                // Mini split-time class card 1 (Cyan bar)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(36.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(miniCard1Bg)
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .width(3.dp)
                            .height(22.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(Color(0xFF32ADE6))
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Box(
                            modifier = Modifier
                                .width(52.dp)
                                .height(5.dp)
                                .clip(CircleShape)
                                .background(inkColor.copy(alpha = 0.80f))
                        )
                        Box(
                            modifier = Modifier
                                .width(34.dp)
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF8E8E93).copy(alpha = 0.50f))
                        )
                    }
                }

                // Mini split-time class card 2 (Purple bar)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(36.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(miniCard2Bg)
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .width(3.dp)
                            .height(22.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(Color(0xFFBF5AF2))
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Box(
                            modifier = Modifier
                                .width(44.dp)
                                .height(5.dp)
                                .clip(CircleShape)
                                .background(inkColor.copy(alpha = 0.80f))
                        )
                        Box(
                            modifier = Modifier
                                .width(28.dp)
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF8E8E93).copy(alpha = 0.50f))
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = title,
            color = if (isSelected) activeBlue else TextPrimary,
            fontSize = 14.sp,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
        )
        Spacer(modifier = Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .size(20.dp)
                .clip(CircleShape)
                .background(if (isSelected) activeBlue else Color.Transparent)
                .border(
                    width = 1.5.dp,
                    color = if (isSelected) activeBlue else Color(0x738E8E93),
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            if (isSelected) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(13.dp)
                )
            }
        }
    }
}


@Composable
fun WheelOptionPickerDialog(
    visible: Boolean,
    title: String,
    options: List<String>,
    initialIndex: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit
) {
    var selectedIndex by remember { mutableStateOf(initialIndex) }
    
    // Reset selectedIndex when picker becomes visible
    LaunchedEffect(visible) {
        if (visible) {
            selectedIndex = initialIndex
        }
    }

    LiquidDialog(
        visible = visible,
        onDismissRequest = onDismiss,
        title = title
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp, bottom = 10.dp, start = 14.dp, end = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 10.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                WheelPicker(
                    items = options,
                    initialIndex = selectedIndex,
                    onItemSelected = { selectedIndex = it },
                    width = 160.dp
                )
            }

            Spacer(modifier = Modifier.height(4.dp))
            HorizontalDivider(color = CardBackground.copy(alpha = 0.2f))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp)
                    .height(38.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LiquidDialogButton(
                    text = "Cancel",
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
                LiquidDialogButton(
                    text = "Confirm",
                    onClick = {
                        onConfirm(selectedIndex)
                        onDismiss()
                    },
                    isPrimary = true,
                    accentColor = WaterBlue,
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
            }
        }
    }
}

@Composable
fun <T> SegmentedControl(
    items: List<Pair<T, String>>,
    selectedItem: T,
    onItemSelected: (T) -> Unit,
    enabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(34.dp)
            .background(CardBackground.copy(alpha = 0.4f), CircleShape)
            .border(1.dp, FrostedGlassBorder.copy(alpha = 0.2f), CircleShape)
            .padding(2.dp)
            .graphicsLayer(alpha = if (enabled) 1f else 0.5f),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        items.forEach { (value, label) ->
            val isSelected = value == selectedItem
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .background(
                        color = if (isSelected) Color.White.copy(alpha = 0.08f) else Color.Transparent,
                        shape = CircleShape
                    )
                    .border(
                        width = if (isSelected) 1.dp else 0.dp,
                        color = if (isSelected) FrostedGlassBorder.copy(alpha = 0.3f) else Color.Transparent,
                        shape = CircleShape
                    )
                    .clickable(enabled = enabled) { onItemSelected(value) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    color = if (isSelected) WaterBlue else TextSecondary,
                    fontSize = 11.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                )
            }
        }
    }
}

@Composable
fun GeminiSettingsDialog(
    visible: Boolean,
    currentKey: String?,
    currentModel: String,
    onSave: (apiKey: String?, model: String) -> Unit,
    onDismiss: () -> Unit,
    onTestConnection: (suspend (apiKey: String, model: String) -> Result<String>)? = null
) {
    var apiKeyText by remember(visible, currentKey) { mutableStateOf(currentKey ?: "") }
    var selectedModel by remember(visible, currentModel) { mutableStateOf(currentModel) }
    var showConfirmRemoveKey by remember { mutableStateOf(false) }
    var isTestingConnection by remember { mutableStateOf(false) }
    var connectionFeedback by remember(visible) { mutableStateOf<Pair<Boolean, String>?>(null) }
    val testScope = rememberCoroutineScope()
    val uriHandler = androidx.compose.ui.platform.LocalUriHandler.current

    LiquidDialog(
        visible = visible,
        onDismissRequest = onDismiss,
        title = "Flow AI & Gemini"
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp, bottom = 12.dp, start = 16.dp, end = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                "Enter your Google Gemini API key to enable advanced natural reasoning and multi-step actions. If offline or no key is set, Flow AI uses 100% offline semantic intelligence.",
                color = TextSecondary,
                fontSize = 12.sp,
                lineHeight = 17.sp
            )

            // API Key text input
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("API Key", color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                BasicTextField(
                    value = apiKeyText,
                    onValueChange = { apiKeyText = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.White.copy(alpha = 0.06f))
                        .border(0.5.dp, FrostedGlassBorder.copy(alpha = 0.3f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    textStyle = TextStyle(color = TextPrimary, fontSize = 13.sp),
                    cursorBrush = SolidColor(Color(0xFF8B5CF6)),
                    decorationBox = { innerTextField ->
                        if (apiKeyText.isEmpty()) {
                            Text("Paste Google AI Studio key (AIza...)", color = TextSecondary.copy(alpha = 0.5f), fontSize = 13.sp)
                        }
                        innerTextField()
                    }
                )
            }

            // Get Key Link
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        uriHandler.openUri("https://aistudio.google.com/app/apikey")
                    },
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                    contentDescription = null,
                    tint = Color(0xFF6C63FF),
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    "Get a free API key at Google AI Studio ↗",
                    color = Color(0xFF6C63FF),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            // Model Selector (Gemini 2.5 Flash / Pro / Flash-Lite matching iOS FlowAiView.swift)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Model", color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val models = listOf(
                        "gemini-2.5-flash" to "2.5 Flash",
                        "gemini-2.5-pro" to "2.5 Pro",
                        "gemini-2.5-flash-lite" to "2.5 Flash-Lite"
                    )
                    models.forEach { (id, label) ->
                        val isSelected = selectedModel == id
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (isSelected) Color(0xFF8B5CF6).copy(alpha = 0.22f)
                                    else Color.White.copy(alpha = 0.04f)
                                )
                                .border(
                                    width = if (isSelected) 1.dp else 0.5.dp,
                                    color = if (isSelected) Color(0xFF8B5CF6) else FrostedGlassBorder.copy(alpha = 0.2f),
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .clickable {
                                    selectedModel = id
                                    connectionFeedback = null
                                }
                                .padding(vertical = 8.dp, horizontal = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                color = if (isSelected) Color(0xFFC084FC) else TextSecondary,
                                fontSize = 11.5.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            if (onTestConnection != null && apiKeyText.isNotBlank()) {
                LiquidDialogButton(
                    onClick = {
                        if (!isTestingConnection) {
                            isTestingConnection = true
                            connectionFeedback = null
                            testScope.launch {
                                val res = onTestConnection(apiKeyText, selectedModel)
                                isTestingConnection = false
                                connectionFeedback = res.fold(
                                    onSuccess = { true to it },
                                    onFailure = { false to (it.message ?: "Connection failed") }
                                )
                            }
                        }
                    },
                    accentColor = Color(0xFF007AFF),
                    modifier = Modifier.fillMaxWidth().height(38.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (isTestingConnection) {
                            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = Color(0xFF007AFF))
                        } else {
                            Icon(Icons.Default.Wifi, null, tint = Color(0xFF007AFF), modifier = Modifier.size(16.dp))
                        }
                        Text(
                            text = if (isTestingConnection) "Testing Connection..." else "Test API Connection",
                            color = Color(0xFF007AFF),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            connectionFeedback?.let { (isOk, feedbackMsg) ->
                val bannerColor = if (isOk) Color(0xFF34C759) else Color(0xFFFF453A)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(bannerColor.copy(alpha = 0.14f))
                        .border(0.75.dp, bannerColor.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = if (isOk) Icons.Default.CheckCircle else Icons.Default.Error,
                        contentDescription = null,
                        tint = bannerColor,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = feedbackMsg,
                        color = bannerColor,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
            HorizontalDivider(color = Color.White.copy(alpha = 0.1f))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(38.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (apiKeyText.isNotBlank()) {
                    LiquidDialogButton(
                        text = "Clear Key",
                        onClick = { showConfirmRemoveKey = true },
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    )
                } else {
                    LiquidDialogButton(
                        text = "Cancel",
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    )
                }
                LiquidDialogButton(
                    text = "Save",
                    onClick = {
                        onSave(apiKeyText.ifBlank { null }, selectedModel)
                        onDismiss()
                    },
                    isPrimary = true,
                    accentColor = Color(0xFF8B5CF6),
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
            }
        }
    }

    if (showConfirmRemoveKey) {
        LiquidDeleteConfirmationDialog(
            title = "Remove Stored API Key?",
            message = "Flow AI will revert to offline mode unless a Google Gemini API key is configured.",
            confirmLabel = "Remove Key",
            onConfirm = {
                apiKeyText = ""
                onSave(null, selectedModel)
                onDismiss()
            },
            onDismiss = { showConfirmRemoveKey = false }
        )
    }
}

@Composable
private fun SettingsMenuPillButton(
    text: String,
    tint: Color,
    onAnchorBounds: (Rect) -> Unit,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .liquidMenuAnchor(onAnchorBounds)
            .clip(CircleShape)
            .background(tint.copy(alpha = 0.14f))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = text,
                color = tint,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
            Icon(
                imageVector = Icons.Default.UnfoldMore,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

