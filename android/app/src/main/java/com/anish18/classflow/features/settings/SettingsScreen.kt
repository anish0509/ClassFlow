package com.anish18.classflow.features.settings

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Build
import android.widget.Toast
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.app.PendingIntent
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.anish18.classflow.core.data.model.isActiveOnDate
import com.anish18.classflow.core.designsystem.components.IosIconBadge
import com.anish18.classflow.core.designsystem.components.toLiquidGlassBackdrop
import com.anish18.classflow.core.designsystem.glass.agsl.components.LiquidGlassMenu
import com.anish18.classflow.core.designsystem.glass.agsl.components.LiquidGlassMenuDivider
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import com.anish18.classflow.core.sync.AutoBackupManager
import com.anish18.classflow.core.designsystem.components.IosIconBadge
import androidx.compose.ui.res.painterResource
import com.anish18.classflow.R
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
import androidx.compose.ui.unit.IntOffset
import androidx.core.content.FileProvider
import androidx.hilt.navigation.compose.hiltViewModel
import com.anish18.classflow.core.data.model.Semester
import com.anish18.classflow.core.designsystem.components.LiquidToggle
import com.anish18.classflow.core.designsystem.components.LiquidButton
import com.anish18.classflow.core.designsystem.components.LiquidIconButton
import com.anish18.classflow.core.designsystem.components.LocalBackdrop
import com.anish18.classflow.core.designsystem.components.CupertinoTopAppBar
import com.anish18.classflow.core.designsystem.components.rememberInlineLargeTitleState
import com.anish18.classflow.core.designsystem.components.rememberScrollEdgeProgress
import androidx.compose.ui.graphics.graphicsLayer
import com.anish18.classflow.core.designsystem.components.liquidGlassButtonInput
import com.anish18.classflow.core.designsystem.components.rememberLiquidGlassButtonMotion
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
import com.anish18.classflow.core.designsystem.components.LiquidDialog
import com.anish18.classflow.core.designsystem.components.LiquidHeader
import com.anish18.classflow.core.designsystem.components.GlassTextButton
import com.anish18.classflow.core.designsystem.components.LiquidButton
import com.anish18.classflow.core.designsystem.components.LiquidDialogButton
import com.anish18.classflow.core.designsystem.components.AppTextField
import com.anish18.classflow.core.designsystem.components.AddSemesterLiquidDialog
import com.anish18.classflow.core.designsystem.components.LiquidFormDivider
import com.anish18.classflow.core.designsystem.components.LiquidFormPickerPillContent
import com.anish18.classflow.core.designsystem.components.LiquidFormPickerRow
import com.anish18.classflow.core.designsystem.components.LiquidFormSection
import com.anish18.classflow.core.designsystem.components.LiquidSheetActionPill
import com.anish18.classflow.core.designsystem.components.LiquidSheetTopBar
import com.anish18.classflow.core.designsystem.components.LocalLiquidDialogDismiss
import com.anish18.classflow.core.designsystem.components.liquidFormPickerBorderColor
import com.anish18.classflow.core.designsystem.components.liquidFormPickerSurfaceColor
import com.anish18.classflow.core.designsystem.components.liquidIosGroupedCardColor
import com.anish18.classflow.core.designsystem.components.liquidIosSheetBackground
import com.anish18.classflow.core.designsystem.components.ClassesWidgetPreviewCard
import com.anish18.classflow.core.designsystem.components.LiquidAlertAction
import com.anish18.classflow.core.designsystem.components.LiquidAlertActionRole
import com.anish18.classflow.core.designsystem.components.LiquidAlertDialog
import com.anish18.classflow.core.designsystem.components.LiquidDeleteConfirmationDialog
import com.anish18.classflow.core.designsystem.components.TasksWidgetPreviewCard
import com.anish18.classflow.core.designsystem.components.triggerAllWidgetsRefresh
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
    val semesters by viewModel.semesters.collectAsStateWithLifecycle()
    val activeSemester by viewModel.activeSemester.collectAsStateWithLifecycle()
    val courses by viewModel.courses.collectAsStateWithLifecycle()
    val classes by viewModel.classes.collectAsStateWithLifecycle()
    val tasks by viewModel.tasks.collectAsStateWithLifecycle()
    val holidays by viewModel.holidays.collectAsStateWithLifecycle()
    val geminiApiKey by viewModel.geminiApiKey.collectAsStateWithLifecycle()
    val geminiModel by viewModel.geminiModel.collectAsStateWithLifecycle()
    val screenBackdrop = LocalBackdrop.current
    val mainContentBackdrop = rememberLayerBackdrop()
    val combinedMainBackdrop = rememberCombinedBackdrop(screenBackdrop, mainContentBackdrop)
    val liquidMainBackdrop = remember(combinedMainBackdrop) { combinedMainBackdrop.toLiquidGlassBackdrop() }
    val mainScrollState = rememberLazyListState()

    val context = androidx.compose.ui.platform.LocalContext.current

    var showAddDialog by remember { mutableStateOf(false) }
    var showGeminiDialog by remember { mutableStateOf(false) }
    var showSemesterSelectDialog by remember { mutableStateOf(false) }
    var showSemesterMenu by remember { mutableStateOf(false) }
    var isSemesterMenuOriginHidden by remember { mutableStateOf(false) }
    var isSemesterMenuMounted by remember { mutableStateOf(false) }
    var activeSemesterAnchor by remember { mutableStateOf<Rect?>(null) }
    val semesterMenuAnchorHolder = remember { AnchorBoundsHolder() }
    var showShareMenu by remember { mutableStateOf(false) }
    var isShareMenuOriginHidden by remember { mutableStateOf(false) }
    var isShareMenuMounted by remember { mutableStateOf(false) }
    var activeShareAnchor by remember { mutableStateOf<Rect?>(null) }
    val shareMenuAnchorHolder = remember { AnchorBoundsHolder() }
    var showImportMenu by remember { mutableStateOf(false) }
    var isImportMenuOriginHidden by remember { mutableStateOf(false) }
    var isImportMenuMounted by remember { mutableStateOf(false) }
    var activeImportAnchor by remember { mutableStateOf<Rect?>(null) }
    val importMenuAnchorHolder = remember { AnchorBoundsHolder() }
    var showClearDataDialog by remember { mutableStateOf(false) }
    var showClassPickerSheet by remember { mutableStateOf(false) }
    var isClassPickerActive by remember { mutableStateOf(false) }
    var showTaskPickerSheet by remember { mutableStateOf(false) }
    var isTaskPickerActive by remember { mutableStateOf(false) }

    LaunchedEffect(currentPage) {
        if (currentPage != SettingsPage.MAIN) {
            showSemesterMenu = false
            isSemesterMenuOriginHidden = false
            isSemesterMenuMounted = false
            showShareMenu = false
            isShareMenuOriginHidden = false
            isShareMenuMounted = false
            showImportMenu = false
            isImportMenuOriginHidden = false
            isImportMenuMounted = false
        }
        if (currentPage != SettingsPage.NOTIFICATIONS) {
            showClassPickerSheet = false
            isClassPickerActive = false
            showTaskPickerSheet = false
            isTaskPickerActive = false
        }
    }
    
    // Semester Edit/Delete Dialog states
    var selectedSemesterToEdit by remember { mutableStateOf<Semester?>(null) }
    var showEditSemesterDialog by remember { mutableStateOf(false) }

    var selectedSemesterToDelete by remember { mutableStateOf<Semester?>(null) }
    var showDeleteSemesterWarning by remember { mutableStateOf(false) }
    
    // Share/Import QR display & dialog states
    var showShareDialog by remember { mutableStateOf(false) }
    var showImportDialog by remember { mutableStateOf(false) }
    var showQrCodeDisplay by remember { mutableStateOf(false) }
    var qrBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var showHolidayManagerDialog by remember { mutableStateOf(false) }
    var showDndPermissionDialog by remember { mutableStateOf(false) }
    var showAutoBackupDialog by remember { mutableStateOf(false) }
    val coroutineScope = rememberCoroutineScope()
    var pendingRestorePayload by remember { mutableStateOf<String?>(null) }
    var pendingRestoreSourceLabel by remember { mutableStateOf("backup") }
    var showRestoreConfirmDialog by remember { mutableStateOf(false) }

    val handleQrPayload: (String) -> Unit = { rawValue ->
        if (rawValue.isNotBlank()) {
            pendingRestorePayload = rawValue
            pendingRestoreSourceLabel = "QR code"
            showRestoreConfirmDialog = true
        }
    }

    // Persistent setting states
    val notificationsEnabled by viewModel.notificationsEnabled.collectAsStateWithLifecycle()
    val classReminderBuffer by viewModel.classReminderBuffer.collectAsStateWithLifecycle()
    val taskReminderEnabled by viewModel.taskReminderEnabled.collectAsStateWithLifecycle()
    val taskReminderBuffer by viewModel.taskReminderBuffer.collectAsStateWithLifecycle()
    val examReminderEnabled by viewModel.examReminderEnabled.collectAsStateWithLifecycle()
    val liveClassNotificationEnabled by viewModel.liveClassNotificationEnabled.collectAsStateWithLifecycle()
    val autoBackupEnabled by viewModel.autoBackupEnabled.collectAsStateWithLifecycle()
    val autoBackupFolderUri by viewModel.autoBackupFolderUri.collectAsStateWithLifecycle()
    val lastAutoBackupAt by viewModel.lastAutoBackupAt.collectAsStateWithLifecycle()
    val liveScanner = remember { GmsBarcodeScanning.getClient(context) }

    val classBufferOptions = remember {
        listOf(
            5 to "5 mins before",
            10 to "10 mins before",
            15 to "15 mins before",
            30 to "30 mins before",
            60 to "1 hour before"
        )
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ -> }

    val requestNotificationPermissionIfFirstTime: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            val prefs = context.getSharedPreferences("classflow_prefs", Context.MODE_PRIVATE)
            if (!prefs.getBoolean("notification_permission_prompted", false)) {
                prefs.edit().putBoolean("notification_permission_prompted", true).apply()
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    val taskBufferOptions = remember {
        listOf(
            10 to "10 mins before",
            30 to "30 mins before",
            60 to "1 hour before",
            120 to "2 hours before",
            240 to "4 hours before"
        )
    }

    // File Picker for restoring JSON or .cf1 backups (Drive / Files compatible)
    val jsonFilePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        uri?.let { pickedUri ->
            coroutineScope.launch {
                val readResult = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    runCatching {
                        val maxBytes = 16 * 1024 * 1024
                        val stream = context.contentResolver.openInputStream(pickedUri)
                            ?: throw java.io.IOException("Unable to open selected file.")
                        stream.use { input ->
                            val out = java.io.ByteArrayOutputStream()
                            val buf = ByteArray(8192)
                            var total = 0
                            while (true) {
                                val read = input.read(buf)
                                if (read <= 0) break
                                total += read
                                if (total > maxBytes) {
                                    throw java.io.IOException("Backup file exceeds 16 MB limit.")
                                }
                                out.write(buf, 0, read)
                            }
                            out.toString(Charsets.UTF_8.name())
                        }
                    }
                }
                readResult.onSuccess { json ->
                    if (json.isNotBlank()) {
                        pendingRestorePayload = json
                        pendingRestoreSourceLabel = "backup file"
                        showRestoreConfirmDialog = true
                    } else {
                        Toast.makeText(context, "Selected backup file is empty.", Toast.LENGTH_LONG).show()
                    }
                }.onFailure {
                    Toast.makeText(context, "Error reading backup file (check file type and 16 MB limit).", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    val backupFolderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri: Uri? ->
        if (uri != null) {
            val linked = runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or
                        android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
                true
            }.getOrDefault(false)
            if (linked) {
                viewModel.setAutoBackupFolderUri(uri)
                Toast.makeText(context, "Auto-backup folder linked!", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(context, "Could not persist folder permission. Please choose another folder.", Toast.LENGTH_LONG).show()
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
                                handleQrPayload(rawValue)
                            } else {
                                decodeWithZxingFallback(bitmap, context, handleQrPayload)
                            }
                        }
                        .addOnFailureListener {
                            decodeWithZxingFallback(bitmap, context, handleQrPayload)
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

    val isAnyMainDialogOpen = showAddDialog || showGeminiDialog || showSemesterSelectDialog ||
        showClearDataDialog || showEditSemesterDialog ||
        showDeleteSemesterWarning || showShareDialog || showImportDialog ||
        showQrCodeDisplay || showHolidayManagerDialog || showDndPermissionDialog ||
        showAutoBackupDialog || showRestoreConfirmDialog

    AnimatedContent(
        targetState = currentPage,
        transitionSpec = {
            val slideSpec = tween<IntOffset>(durationMillis = 280, easing = FastOutSlowInEasing)
            val transform = if (targetState != SettingsPage.MAIN) {
                slideInHorizontally(
                    initialOffsetX = { fullWidth -> fullWidth },
                    animationSpec = slideSpec
                ).togetherWith(
                    slideOutHorizontally(
                        targetOffsetX = { fullWidth -> -fullWidth },
                        animationSpec = slideSpec
                    )
                )
            } else {
                slideInHorizontally(
                    initialOffsetX = { fullWidth -> -fullWidth },
                    animationSpec = slideSpec
                ).togetherWith(
                    slideOutHorizontally(
                        targetOffsetX = { fullWidth -> fullWidth },
                        animationSpec = slideSpec
                    )
                )
            }
            transform.using(null)
        },
        label = "SettingsPageTransition",
        modifier = Modifier.fillMaxSize()
    ) { page ->
        when (page) {
            SettingsPage.MAIN -> {
                Box(modifier = Modifier.fillMaxSize()) {
                    val q = searchQuery.trim().lowercase()
                    val showAll = q.isEmpty()
                    val headerState = rememberInlineLargeTitleState(mainScrollState)
                    val scrollEdgeProgress = headerState.scrollEdgeProgress
                    val navTitleVisible = headerState.navTitleVisible
                    val mainNeedsCapture = (currentPage == SettingsPage.MAIN) && (
                        scrollEdgeProgress > 0.001f ||
                            isSemesterMenuMounted || isShareMenuMounted || isImportMenuMounted ||
                            isAnyMainDialogOpen
                        )

                    @OptIn(ExperimentalFoundationApi::class)
                    CompositionLocalProvider(
                        LocalOverscrollConfiguration provides null
                    ) {
                        val imeBottom = WindowInsets.ime.asPaddingValues().calculateBottomPadding()
                        LazyColumn(
                            state = mainScrollState,
                            modifier = modifier
                                .fillMaxSize()
                                .layerBackdrop(mainContentBackdrop, captureEnabled = mainNeedsCapture),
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
                                        .graphicsLayer { alpha = headerState.largeTitleAlpha }
                                        .padding(start = 4.dp, end = 4.dp, top = 2.dp, bottom = 2.dp)
                                )
                            }

                            if (showAll) {
                                // Section 1: Academic
                                item {
                                    SettingSectionHeader("Academic")
                                    LiquidSettingSectionCard {
                                        Box {
                                            val openSemesterMenu = {
                                                val bounds = semesterMenuAnchorHolder.value
                                                if (bounds != null && bounds != Rect.Zero) {
                                                    activeSemesterAnchor = bounds
                                                    isSemesterMenuMounted = true
                                                    showSemesterMenu = true
                                                }
                                            }
                                            SettingItem(
                                                iconRes = R.drawable.ic_course,
                                                iconBgColor = IosBlue,
                                                title = "Current Semester",
                                                showChevron = false,
                                                onClick = openSemesterMenu,
                                                trailingContent = {
                                                    SettingsMenuPillButton(
                                                        text = activeSemester?.name ?: "All Semesters",
                                                        tint = IosBlue,
                                                        originHidden = isSemesterMenuOriginHidden,
                                                        onAnchorBounds = { bounds ->
                                                            semesterMenuAnchorHolder.value = bounds
                                                            if (isSemesterMenuMounted) {
                                                                activeSemesterAnchor = bounds
                                                            }
                                                        },
                                                        onClick = openSemesterMenu
                                                    )
                                                }
                                            )
                                            val semesterAnchor = activeSemesterAnchor
                                            if (isSemesterMenuMounted && semesterAnchor != null) {
                                                val semesterLabel = activeSemester?.name ?: "All Semesters"
                                                val menuBlue = if (ThemeState.isDark) Color(0xFF0A84FF) else Color(0xFF007AFF)
                                                val menuItemStyle = remember { TextStyle(fontSize = 15.5.sp, fontFamily = InterFontFamily) }
                                                LiquidGlassMenu(
                                                    expanded = showSemesterMenu,
                                                    onDismissRequest = { showSemesterMenu = false },
                                                    anchorBounds = semesterAnchor,
                                                    backdrop = liquidMainBackdrop,
                                                    width = 240.dp,
                                                    cornerRadius = 32.dp,
                                                    anchorSurfaceColor = IosBlue.copy(alpha = 0.14f),
                                                    anchorBorderColor = IosBlue.copy(alpha = 0.26f),
                                                    anchorContent = {
                                                        SettingsMenuPillContent(
                                                            text = semesterLabel,
                                                            tint = IosBlue
                                                        )
                                                    },
                                                    onOriginVisibilityChanged = { hidden ->
                                                        isSemesterMenuOriginHidden = hidden
                                                    },
                                                    onCollapseFinished = {
                                                        isSemesterMenuOriginHidden = false
                                                        isSemesterMenuMounted = false
                                                    }
                                                ) {
                                                    var semRowIdx = 0
                                                    semesters.forEach { sem ->
                                                        LiquidGlassMenuItem(
                                                            text = if (sem.isActive) "${sem.name} (Active)" else sem.name,
                                                            selected = sem.isActive,
                                                            textStyle = menuItemStyle,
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
                                                        textStyle = menuItemStyle,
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
                                                        LiquidGlassMenuItem(
                                                            text = "Manage Semesters",
                                                            textStyle = menuItemStyle,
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
                                            val openShareMenu = {
                                                val bounds = shareMenuAnchorHolder.value
                                                if (bounds != null && bounds != Rect.Zero) {
                                                    activeShareAnchor = bounds
                                                    isShareMenuMounted = true
                                                    showShareMenu = true
                                                }
                                            }
                                            SettingItem(
                                                iconRes = R.drawable.ic_settings_share,
                                                iconBgColor = IosBlue,
                                                title = "Share Timetable",
                                                showChevron = false,
                                                trailingContent = {
                                                    SettingsMenuPillButton(
                                                        text = "Share",
                                                        tint = IosBlue,
                                                        originHidden = isShareMenuOriginHidden,
                                                        onAnchorBounds = { bounds ->
                                                            shareMenuAnchorHolder.value = bounds
                                                            if (isShareMenuMounted) {
                                                                activeShareAnchor = bounds
                                                            }
                                                        },
                                                        onClick = openShareMenu
                                                    )
                                                },
                                                onClick = openShareMenu
                                            )
                                            val shareAnchor = activeShareAnchor
                                            if (isShareMenuMounted && shareAnchor != null) {
                                                val menuBlue = if (ThemeState.isDark) Color(0xFF0A84FF) else Color(0xFF007AFF)
                                                val menuItemStyle = remember { TextStyle(fontSize = 15.5.sp, fontFamily = InterFontFamily) }
                                                LiquidGlassMenu(
                                                    expanded = showShareMenu,
                                                    onDismissRequest = { showShareMenu = false },
                                                    anchorBounds = shareAnchor,
                                                    backdrop = liquidMainBackdrop,
                                                    width = 230.dp,
                                                    cornerRadius = 28.dp,
                                                    anchorSurfaceColor = IosBlue.copy(alpha = 0.14f),
                                                    anchorBorderColor = IosBlue.copy(alpha = 0.26f),
                                                    anchorContent = {
                                                        SettingsMenuPillContent(
                                                            text = "Share",
                                                            tint = IosBlue
                                                        )
                                                    },
                                                    onOriginVisibilityChanged = { hidden ->
                                                        isShareMenuOriginHidden = hidden
                                                    },
                                                    onCollapseFinished = {
                                                        isShareMenuOriginHidden = false
                                                        isShareMenuMounted = false
                                                    }
                                                ) {
                                                    var shareIdx = 0
                                                    LiquidGlassMenuItem(
                                                        text = "Show QR Code",
                                                        textStyle = menuItemStyle,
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
                                                    LiquidGlassMenuItem(
                                                        text = "Share JSON Backup",
                                                        textStyle = menuItemStyle,
                                                        selectedColor = menuBlue,
                                                        modifier = Modifier.liquidMenuItemReveal(shareIdx++),
                                                        leadingIcon = {
                                                            Icon(
                                                                imageVector = Icons.Default.IosShare,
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
                                                    LiquidGlassMenuItem(
                                                        text = "Share .cf1 Archive",
                                                        textStyle = menuItemStyle,
                                                        selectedColor = menuBlue,
                                                        modifier = Modifier.liquidMenuItemReveal(shareIdx),
                                                        leadingIcon = {
                                                            Icon(
                                                                imageVector = Icons.Default.Archive,
                                                                contentDescription = null,
                                                                tint = menuBlue,
                                                                modifier = Modifier.size(18.dp)
                                                            )
                                                        },
                                                        onClick = {
                                                            showShareMenu = false
                                                            viewModel.exportBackup { json ->
                                                                val cf1 = AutoBackupManager.compressQrPayload(json)
                                                                shareFileHelper(context, "classflow_backup.cf1", cf1, "application/octet-stream")
                                                            }
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                        IosSettingDivider()
                                        Box {
                                            val openImportMenu = {
                                                val bounds = importMenuAnchorHolder.value
                                                if (bounds != null && bounds != Rect.Zero) {
                                                    activeImportAnchor = bounds
                                                    isImportMenuMounted = true
                                                    showImportMenu = true
                                                }
                                            }
                                            SettingItem(
                                                iconRes = R.drawable.ic_settings_import,
                                                iconBgColor = IosGreen,
                                                title = "Import Timetable",
                                                showChevron = false,
                                                trailingContent = {
                                                    SettingsMenuPillButton(
                                                        text = "Import",
                                                        tint = IosGreen,
                                                        originHidden = isImportMenuOriginHidden,
                                                        onAnchorBounds = { bounds ->
                                                            importMenuAnchorHolder.value = bounds
                                                            if (isImportMenuMounted) {
                                                                activeImportAnchor = bounds
                                                            }
                                                        },
                                                        onClick = openImportMenu
                                                    )
                                                },
                                                onClick = openImportMenu
                                            )
                                            val importAnchor = activeImportAnchor
                                            if (isImportMenuMounted && importAnchor != null) {
                                                val menuGreen = Color(0xFF34C759)
                                                val menuItemStyle = remember { TextStyle(fontSize = 15.5.sp, fontFamily = InterFontFamily) }
                                                LiquidGlassMenu(
                                                    expanded = showImportMenu,
                                                    onDismissRequest = { showImportMenu = false },
                                                    anchorBounds = importAnchor,
                                                    backdrop = liquidMainBackdrop,
                                                    width = 244.dp,
                                                    cornerRadius = 32.dp,
                                                    anchorSurfaceColor = IosGreen.copy(alpha = 0.14f),
                                                    anchorBorderColor = IosGreen.copy(alpha = 0.26f),
                                                    anchorContent = {
                                                        SettingsMenuPillContent(
                                                            text = "Import",
                                                            tint = IosGreen
                                                        )
                                                    },
                                                    onOriginVisibilityChanged = { hidden ->
                                                        isImportMenuOriginHidden = hidden
                                                    },
                                                    onCollapseFinished = {
                                                        isImportMenuOriginHidden = false
                                                        isImportMenuMounted = false
                                                    }
                                                ) {
                                                    var importIdx = 0
                                                    LiquidGlassMenuItem(
                                                        text = "Scan QR Code",
                                                        textStyle = menuItemStyle,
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
                                                                        handleQrPayload(payload)
                                                                    }
                                                                }
                                                                .addOnFailureListener {
                                                                    Toast.makeText(context, "Scanning failed or cancelled.", Toast.LENGTH_SHORT).show()
                                                                }
                                                        }
                                                    )
                                                    LiquidGlassMenuItem(
                                                        text = "Scan QR Screenshot",
                                                        textStyle = menuItemStyle,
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
                                                    LiquidGlassMenuItem(
                                                        text = "Import Backup (.json / .cf1)",
                                                        textStyle = menuItemStyle,
                                                        selectedColor = menuGreen,
                                                        modifier = Modifier.liquidMenuItemReveal(importIdx),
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
                                                            jsonFilePickerLauncher.launch(arrayOf("application/json", "application/octet-stream", "*/*"))
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                        IosSettingDivider()
                                        val lastBackupLabel = if (lastAutoBackupAt > 0L) {
                                            java.time.Instant.ofEpochMilli(lastAutoBackupAt)
                                                .atZone(java.time.ZoneId.systemDefault())
                                                .format(java.time.format.DateTimeFormatter.ofPattern("d MMM, HH:mm"))
                                        } else {
                                            null
                                        }
                                        val autoBackupSubtitle = when {
                                            autoBackupFolderUri != null && lastBackupLabel != null -> "Mirror folder • $lastBackupLabel"
                                            autoBackupFolderUri != null -> "Mirror folder linked"
                                            lastBackupLabel != null -> "Last: $lastBackupLabel"
                                            else -> "Tap to link folder or back up"
                                        }
                                        SettingItem(
                                            icon = Icons.Default.Backup,
                                            iconBgColor = IosGreen,
                                            title = "Auto-Backup (.cf1)",
                                            subtitle = autoBackupSubtitle,
                                            showChevron = false,
                                            onClick = { showAutoBackupDialog = true },
                                            trailingContent = {
                                                LiquidToggle(
                                                    checked = autoBackupEnabled,
                                                    onCheckedChange = { viewModel.setAutoBackupEnabled(it) },
                                                    backdrop = screenBackdrop,
                                                    activeColor = IosGreen
                                                )
                                            }
                                        )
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
                                            statusValue = "v1.0.0",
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
                                            listOf("import timetable", "restore", "cf1", "scan") to "import",
                                            listOf("auto-backup", "auto backup", "mirror folder", "folder backup") to "auto_backup",
                                            listOf("export calendar", "ics", "calendar") to "ics",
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
                                                    "auto_backup" -> SettingItem(
                                                        icon = Icons.Default.CloudDone,
                                                        iconBgColor = IosTeal,
                                                        title = "Auto-Backup (.cf1)",
                                                        statusValue = "Data & Backup",
                                                        onClick = {
                                                            onSearchResultSelected()
                                                            showAutoBackupDialog = true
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
                                                        statusValue = "v1.0.0",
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
                        backdrop = if (scrollEdgeProgress > 0.001f) combinedMainBackdrop else screenBackdrop,
                        modifier = Modifier.align(Alignment.TopCenter)
                    )
                }
            }

            SettingsPage.NOTIFICATIONS -> {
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
                val notificationsNeedsCapture = (currentPage == SettingsPage.NOTIFICATIONS) && (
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
                        onBack = { currentPage = SettingsPage.MAIN },
                        scrollEdgeProgress = notificationsEdgeProgress,
                        backdrop = if (notificationsEdgeProgress > 0.001f) combinedNotificationsBackdrop else screenBackdrop
                    )
                }
            }

            SettingsPage.APPEARANCE -> {
                val appearanceListState = rememberLazyListState()
                val appearanceEdgeProgress = rememberScrollEdgeProgress(appearanceListState)
                val appearanceContentBackdrop = rememberLayerBackdrop()
                val combinedAppearanceBackdrop = rememberCombinedBackdrop(screenBackdrop, appearanceContentBackdrop)
                val appearanceNeedsCapture = (currentPage == SettingsPage.APPEARANCE) && appearanceEdgeProgress > 0.001f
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
                        onBack = { currentPage = SettingsPage.MAIN },
                        scrollEdgeProgress = appearanceEdgeProgress,
                        backdrop = if (appearanceEdgeProgress > 0.001f) combinedAppearanceBackdrop else screenBackdrop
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

                val widgetsListState = rememberLazyListState()
                val widgetsEdgeProgress = rememberScrollEdgeProgress(widgetsListState)
                val widgetsContentBackdrop = rememberLayerBackdrop()
                val combinedWidgetsBackdrop = rememberCombinedBackdrop(screenBackdrop, widgetsContentBackdrop)
                val widgetsNeedsCapture = (currentPage == SettingsPage.WIDGETS) && widgetsEdgeProgress > 0.001f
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
                        // Top Widget Sync Card (1:1 iOS WidgetsSettingsView)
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
                        onBack = { currentPage = SettingsPage.MAIN },
                        scrollEdgeProgress = widgetsEdgeProgress,
                        backdrop = if (widgetsEdgeProgress > 0.001f) combinedWidgetsBackdrop else screenBackdrop
                    )
                }
            }

            SettingsPage.LICENSES -> {
                val licensesListState = rememberLazyListState()
                val licensesEdgeProgress = rememberScrollEdgeProgress(licensesListState)
                val licensesContentBackdrop = rememberLayerBackdrop()
                val combinedLicensesBackdrop = rememberCombinedBackdrop(screenBackdrop, licensesContentBackdrop)
                val licensesNeedsCapture = (currentPage == SettingsPage.LICENSES) && licensesEdgeProgress > 0.001f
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
                        scrollEdgeProgress = licensesEdgeProgress,
                        backdrop = if (licensesEdgeProgress > 0.001f) combinedLicensesBackdrop else screenBackdrop
                    )
                }
            }

            SettingsPage.PRIVACY -> {
                val privacyListState = rememberLazyListState()
                val privacyEdgeProgress = rememberScrollEdgeProgress(privacyListState)
                val privacyContentBackdrop = rememberLayerBackdrop()
                val combinedPrivacyBackdrop = rememberCombinedBackdrop(screenBackdrop, privacyContentBackdrop)
                val privacyNeedsCapture = (currentPage == SettingsPage.PRIVACY) && privacyEdgeProgress > 0.001f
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
                        onBack = { currentPage = SettingsPage.MAIN },
                        scrollEdgeProgress = privacyEdgeProgress,
                        backdrop = if (privacyEdgeProgress > 0.001f) combinedPrivacyBackdrop else screenBackdrop
                    )
                }
            }
        }
    }

    CompositionLocalProvider(
        LocalBackdrop provides combinedMainBackdrop,
        LocalLiquidGlassBackdrop provides liquidMainBackdrop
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

    if (showHolidayManagerDialog) {
        AddHolidayLiquidDialog(
            visible = true,
            holidays = holidays,
            onDismissRequest = { showHolidayManagerDialog = false },
            onAddHoliday = { date, reason, isAcademic ->
                viewModel.addHoliday(date, reason, isAcademic)
            },
            onUpdateHoliday = { holiday ->
                viewModel.updateHoliday(holiday)
            },
            onRemoveHoliday = { holiday ->
                viewModel.removeHoliday(holiday)
            },
            backdrop = combinedMainBackdrop
        )
    }

    // Manage Semesters Sheet (1:1 iOS SemestersManageSheet)
    LiquidDialog(
        visible = showSemesterSelectDialog,
        onDismissRequest = { showSemesterSelectDialog = false },
        title = null,
        dialogHeight = 9999.dp,
        topGap = 10.dp,
        cornerRadius = 32.dp,
        avoidNavBar = true,
        showDragHandle = true,
        containerColor = liquidIosSheetBackground(),
        solidContainer = true
    ) {
        val dismissManageSheet = LocalLiquidDialogDismiss.current
        val manageBackdrop = LocalLiquidGlassBackdrop.current ?: liquidMainBackdrop
        val haptic = LocalHapticFeedback.current

        Column(modifier = Modifier.fillMaxWidth()) {
            // Top bar: Left liquid "Done" pill, Right circular "+" button
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(top = 2.dp, bottom = 6.dp)
            ) {
                LiquidSheetActionPill(
                    backdrop = manageBackdrop,
                    onClick = dismissManageSheet,
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .height(38.dp)
                ) {
                    Text(
                        text = "Done",
                        color = WaterBlue,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = InterFontFamily,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }

                LiquidSheetActionPill(
                    backdrop = manageBackdrop,
                    onClick = { showAddDialog = true },
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .size(38.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Add Semester",
                        tint = WaterBlue,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp)
            ) {
                Text(
                    text = "Manage Semesters",
                    color = TextPrimary,
                    fontSize = 31.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.6).sp,
                    fontFamily = InterFontFamily,
                    modifier = Modifier
                        .padding(horizontal = 4.dp)
                        .padding(top = 4.dp, bottom = 14.dp)
                )

                LiquidFormSection(
                    header = "Semesters",
                    containerColor = liquidIosGroupedCardColor(),
                    cornerRadius = 22.dp
                ) {
                    if (semesters.isEmpty()) {
                        Text(
                            text = "No semesters created yet.",
                            color = TextSecondary,
                            fontSize = 15.sp,
                            fontFamily = InterFontFamily,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp)
                        )
                    } else {
                        semesters.forEachIndexed { index, semester ->
                            if (index > 0) {
                                LiquidFormDivider()
                            }
                            val isActive = semester.id == activeSemester?.id || semester.isActive
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        selectedSemesterToEdit = semester
                                        showEditSemesterDialog = true
                                    }
                                    .padding(horizontal = 16.dp, vertical = 13.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .clickable {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            viewModel.setActiveSemester(semester.id)
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isActive) {
                                        Icon(
                                            imageVector = Icons.Default.CheckCircle,
                                            contentDescription = "Active Semester",
                                            tint = WaterBlue,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .size(20.dp)
                                                .border(
                                                    width = 1.6.dp,
                                                    color = TextSecondary.copy(alpha = 0.55f),
                                                    shape = CircleShape
                                                )
                                        )
                                    }
                                }

                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(horizontal = 12.dp)
                                ) {
                                    Text(
                                        text = semester.name,
                                        color = TextPrimary,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        fontFamily = InterFontFamily,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val dateInfo = if (semester.startDate.isNotEmpty() && semester.endDate.isNotEmpty()) {
                                        "${semester.startDate} – ${semester.endDate}"
                                    } else "No date range"
                                    Text(
                                        text = dateInfo,
                                        color = TextSecondary,
                                        fontSize = 12.sp,
                                        fontFamily = FontFamily.Monospace,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(top = 2.dp)
                                    )
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(CircleShape)
                                            .clickable {
                                                selectedSemesterToEdit = semester
                                                showEditSemesterDialog = true
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Edit,
                                            contentDescription = "Edit Semester",
                                            tint = WaterBlue.copy(alpha = 0.90f),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }

                                    Box(
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(CircleShape)
                                            .clickable {
                                                selectedSemesterToDelete = semester
                                                showDeleteSemesterWarning = true
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Delete,
                                            contentDescription = "Delete Semester",
                                            tint = NeonRed.copy(alpha = 0.80f),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(
                    modifier = Modifier
                        .navigationBarsPadding()
                        .height(24.dp)
                )
            }
        }
    }

    // Add Semester Dialog (placed after Manage Semesters so "+" stacks cleanly above it)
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

    // Edit Semester Dialog (1:1 iOS AddSemesterDialog(editingSemester:) modal form sheet)
    AddSemesterLiquidDialog(
        visible = showEditSemesterDialog && selectedSemesterToEdit != null,
        onDismissRequest = {
            showEditSemesterDialog = false
            selectedSemesterToEdit = null
        },
        onCreateSemester = { _, _, _ -> },
        editingSemester = selectedSemesterToEdit,
        onSaveSemester = { name, startDate, endDate, isActive ->
            selectedSemesterToEdit?.let { targetSemester ->
                viewModel.updateSemester(
                    targetSemester.copy(
                        name = name,
                        startDate = startDate,
                        endDate = endDate,
                        isActive = isActive
                    )
                )
            }
            showEditSemesterDialog = false
            selectedSemesterToEdit = null
        }
    )

    // Delete Semester Confirmation Alert
    if (showDeleteSemesterWarning) {
        selectedSemesterToDelete?.let { sem ->
            LiquidDeleteConfirmationDialog(
                title = "Delete Semester?",
                message = "Are you sure you want to delete \"${sem.name}\"? This will permanently remove all courses, schedule slots, exams, and attendance records associated with this semester.",
                confirmLabel = "Delete",
                onConfirm = {
                    viewModel.deleteSemester(sem)
                    selectedSemesterToDelete = null
                    showDeleteSemesterWarning = false
                },
                onDismiss = {
                    selectedSemesterToDelete = null
                    showDeleteSemesterWarning = false
                }
            )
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

    // Unified Import Timetable Dialog (used by search shortcut)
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
                                    handleQrPayload(payload)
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

                // Import Backup File Capsule Button
                LiquidButton(
                    onClick = {
                        showImportDialog = false
                        jsonFilePickerLauncher.launch(arrayOf("application/json", "application/octet-stream", "*/*"))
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
                        Text("Select Backup (.json / .cf1)", color = btnTextColor, fontWeight = FontWeight.Bold)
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
                    qrBitmap?.let { bitmap ->
                        Image(
                            bitmap = bitmap.asImageBitmap(),
                            contentDescription = "QR Code",
                            modifier = Modifier.fillMaxSize()
                        )
                    }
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
                        Icon(Icons.Default.QrCode, null, tint = NeonBlue, modifier = Modifier.size(12.dp))
                        Text("Compressed Schedule Data", color = NeonBlue, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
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

    // Combined Auto-Backup (.cf1) Mirror Folder & Snapshot Alert (1:1 iOS .alert)
    if (showAutoBackupDialog) {
        val lastBackupLabel = if (lastAutoBackupAt > 0L) {
            java.time.Instant.ofEpochMilli(lastAutoBackupAt)
                .atZone(java.time.ZoneId.systemDefault())
                .format(java.time.format.DateTimeFormatter.ofPattern("d MMM, HH:mm"))
        } else {
            "Not backed up yet"
        }
        val stateLabel = if (autoBackupEnabled) "Auto-backup is On" else "Auto-backup is Off"
        val folderLabel = if (autoBackupFolderUri != null) "Mirror folder linked" else "No mirror folder"
        LiquidAlertDialog(
            title = "Auto-Backup (.cf1)",
            message = "$stateLabel • $folderLabel\nLast snapshot: $lastBackupLabel",
            actions = listOf(
                LiquidAlertAction(
                    label = if (autoBackupFolderUri != null) "Change Mirror Folder" else "Choose Mirror Folder",
                    role = LiquidAlertActionRole.Default,
                    dismissOnClick = false,
                    onClick = { backupFolderPickerLauncher.launch(null) }
                ),
                LiquidAlertAction(
                    label = "Back Up Snapshot Now",
                    role = LiquidAlertActionRole.Primary,
                    accentColor = IosBlue,
                    dismissOnClick = false,
                    onClick = {
                        viewModel.runAutoBackupNow { ok ->
                            Toast.makeText(
                                context,
                                if (ok) "Saved .cf1 backup snapshot" else "Auto-backup failed",
                                Toast.LENGTH_SHORT
                            ).show()
                            if (ok) showAutoBackupDialog = false
                        }
                    }
                ),
                LiquidAlertAction(
                    label = "Cancel",
                    role = LiquidAlertActionRole.Cancel,
                    onClick = {}
                )
            ),
            onDismiss = { showAutoBackupDialog = false }
        )
    }

    if (showRestoreConfirmDialog && pendingRestorePayload != null) {
        LiquidDeleteConfirmationDialog(
            title = "Import $pendingRestoreSourceLabel?",
            message = "Full backups replace your existing semesters, courses, classes, attendance, tasks, exams, and syllabus topics. Export a backup first if you want to keep your current data.",
            confirmLabel = "Import",
            isDestructive = false,
            onConfirm = {
                val payload = pendingRestorePayload
                showRestoreConfirmDialog = false
                pendingRestorePayload = null
                if (!payload.isNullOrBlank()) {
                    viewModel.restoreBackup(payload) { success ->
                        val msg = if (success) "Backup imported successfully!" else "Invalid or corrupted backup data."
                        Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                    }
                }
            },
            onDismiss = {
                showRestoreConfirmDialog = false
                pendingRestorePayload = null
            }
        )
    }
    }
}

/**
 * Shared notification buffer/lead-time row with an iOS pill trigger that morphs directly
 * into a Liquid Glass time selection menu.
 */
@Composable
private fun NotificationTimePickerRow(
    icon: ImageVector,
    iconBgColor: Color,
    title: String,
    currentValue: Int,
    currentLabel: String,
    options: List<Pair<Int, String>>,
    accentColor: Color,
    pillTint: Color,
    expanded: Boolean,
    originHidden: Boolean,
    backdrop: Backdrop,
    onExpandedChange: (Boolean) -> Unit,
    onOriginHiddenChange: (Boolean) -> Unit,
    onSelect: (Int) -> Unit,
) {
    val menuItemStyle = remember { TextStyle(fontSize = 15.5.sp, fontFamily = InterFontFamily) }
    val liquidBackdrop = remember(backdrop) { backdrop.toLiquidGlassBackdrop() }
    val anchorHolder = remember { AnchorBoundsHolder() }
    var isMenuMounted by remember { mutableStateOf(false) }
    var activeAnchor by remember { mutableStateOf<Rect?>(null) }

    val openMenu = {
        val bounds = anchorHolder.value
        if (bounds != null && bounds != Rect.Zero) {
            activeAnchor = bounds
            isMenuMounted = true
            onExpandedChange(true)
        }
    }

    Box {
        SettingItem(
            icon = icon,
            iconBgColor = iconBgColor,
            title = title,
            showChevron = false,
            onClick = openMenu,
            trailingContent = {
                SettingsMenuPillButton(
                    text = currentLabel,
                    tint = pillTint,
                    originHidden = originHidden,
                    onAnchorBounds = { bounds ->
                        anchorHolder.value = bounds
                        if (isMenuMounted) {
                            activeAnchor = bounds
                        }
                    },
                    onClick = openMenu
                )
            }
        )
        val anchor = activeAnchor
        if (isMenuMounted && anchor != null) {
            LiquidGlassMenu(
                expanded = expanded,
                onDismissRequest = { onExpandedChange(false) },
                anchorBounds = anchor,
                backdrop = liquidBackdrop,
                width = 236.dp,
                cornerRadius = 32.dp,
                anchorSurfaceColor = pillTint.copy(alpha = 0.14f),
                anchorBorderColor = pillTint.copy(alpha = 0.26f),
                anchorContent = {
                    SettingsMenuPillContent(
                        text = currentLabel,
                        tint = pillTint
                    )
                },
                onOriginVisibilityChanged = onOriginHiddenChange,
                onCollapseFinished = {
                    onOriginHiddenChange(false)
                    isMenuMounted = false
                }
            ) {
                options.forEachIndexed { idx, (minutes, label) ->
                    LiquidGlassMenuItem(
                        text = label,
                        selected = (minutes == currentValue),
                        textStyle = menuItemStyle,
                        selectedColor = accentColor,
                        modifier = Modifier.liquidMenuItemReveal(idx),
                        leadingIcon = {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        onClick = {
                            onSelect(minutes)
                            onExpandedChange(false)
                        }
                    )
                }
            }
        }
    }
}

// File Sharing Helper
private fun shareFileHelper(context: Context, filename: String, content: String, mimeType: String) {
    try {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(exportDir, File(filename).name)
        file.writeText(content)
        val fileUri: Uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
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
    onPayloadDecoded: (String) -> Unit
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
            onPayloadDecoded(resultText)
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
    scrollEdgeProgress: Float = 0f,
    backdrop: Backdrop = LocalBackdrop.current
) {
    CupertinoTopAppBar(
        title = title,
        scrollEdgeProgress = scrollEdgeProgress,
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
    val normalizeGeminiModel: (String) -> String = { raw ->
        val trimmed = raw.trim()
        if (trimmed.isEmpty() || trimmed.contains("1.5") || trimmed.contains("2.0")) {
            "gemini-2.5-flash"
        } else {
            trimmed
        }
    }

    var apiKeyText by remember(visible, currentKey) { mutableStateOf(currentKey ?: "") }
    var selectedModel by remember(visible, currentModel) { mutableStateOf(normalizeGeminiModel(currentModel)) }
    var showApiKey by remember(visible) { mutableStateOf(false) }
    var showModelMenu by remember { mutableStateOf(false) }
    var modelPickerAnchor by remember { mutableStateOf<Rect?>(null) }
    var isModelAnchorHidden by remember { mutableStateOf(false) }
    var showConfirmRemoveKey by remember { mutableStateOf(false) }
    var isTestingConnection by remember { mutableStateOf(false) }
    var connectionFeedback by remember(visible) { mutableStateOf<Pair<Boolean, String>?>(null) }
    val testScope = rememberCoroutineScope()
    val uriHandler = androidx.compose.ui.platform.LocalUriHandler.current
    val isDark = ThemeState.isDark

    val modelOptions = remember {
        listOf(
            Triple("gemini-2.5-flash", "2.5 Flash", "Gemini 2.5 Flash (Fast & Smart)"),
            Triple("gemini-2.5-pro", "2.5 Pro", "Gemini 2.5 Pro (Deep Reasoning)"),
            Triple("gemini-2.5-flash-lite", "2.5 Flash-Lite", "Gemini 2.5 Flash-Lite (Ultra Fast)")
        )
    }
    val selectedModelShortLabel = modelOptions.firstOrNull { it.first == selectedModel }?.second ?: "2.5 Flash"

    LiquidDialog(
        visible = visible,
        onDismissRequest = onDismiss,
        title = null,
        dialogHeight = 9999.dp,
        topGap = 10.dp,
        cornerRadius = 32.dp,
        avoidNavBar = true,
        showDragHandle = true,
        containerColor = liquidIosSheetBackground(),
        solidContainer = true
    ) {
        val dismissSheet = LocalLiquidDialogDismiss.current
        val groupedCardColor = liquidIosGroupedCardColor()
        val sheetGlassBackdrop = LocalLiquidGlassBackdrop.current ?: LocalBackdrop.current.toLiquidGlassBackdrop()
        val trimmedKey = apiKeyText.trim()
        val hasSavedKey = !currentKey.isNullOrBlank()

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
        ) {
            LiquidSheetTopBar(
                title = "Gemini API Setup",
                onCancel = dismissSheet,
                onConfirm = {
                    onSave(trimmedKey.ifEmpty { null }, selectedModel)
                    dismissSheet()
                },
                canConfirm = true,
                confirmText = "Save"
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                // Section 1: Gemini Configuration (matching iOS FlowAiView.swift)
                LiquidFormSection(
                    header = "GEMINI CONFIGURATION",
                    uppercase = true,
                    containerColor = groupedCardColor
                ) {
                    // API Key Row (masked by default with show/hide & clear controls)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .padding(horizontal = 16.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            if (apiKeyText.isEmpty()) {
                                Text(
                                    text = "Paste Gemini API Key",
                                    color = TextMuted.copy(alpha = 0.72f),
                                    fontSize = 15.5.sp,
                                    fontFamily = InterFontFamily
                                )
                            }
                            BasicTextField(
                                value = apiKeyText,
                                onValueChange = {
                                    apiKeyText = it
                                    connectionFeedback = null
                                },
                                singleLine = true,
                                visualTransformation = if (showApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                                textStyle = TextStyle(
                                    color = TextPrimary,
                                    fontSize = 15.5.sp,
                                    fontFamily = InterFontFamily
                                ),
                                cursorBrush = SolidColor(WaterBlue),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        if (apiKeyText.isNotEmpty()) {
                            Icon(
                                imageVector = if (showApiKey) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = if (showApiKey) "Hide API Key" else "Show API Key",
                                tint = TextSecondary,
                                modifier = Modifier
                                    .size(20.dp)
                                    .clickable { showApiKey = !showApiKey }
                            )
                            Box(
                                modifier = Modifier
                                    .size(18.dp)
                                    .clip(CircleShape)
                                    .background(if (isDark) Color.White.copy(alpha = 0.16f) else Color.Black.copy(alpha = 0.12f))
                                    .clickable {
                                        apiKeyText = ""
                                        connectionFeedback = null
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Clear Key",
                                    tint = TextSecondary,
                                    modifier = Modifier.size(11.dp)
                                )
                            }
                        }
                    }

                    LiquidFormDivider()

                    // Model Selector Row (morphing LiquidGlassMenu picker)
                    LiquidFormPickerRow(
                        title = "Model",
                        valueText = selectedModelShortLabel,
                        accentColor = WaterBlue,
                        pickerHidden = isModelAnchorHidden,
                        onPickerBoundsChanged = { bounds ->
                            if (bounds != Rect.Zero) modelPickerAnchor = bounds
                        },
                        onClick = { showModelMenu = true }
                    )

                    if (onTestConnection != null) {
                        LiquidFormDivider()

                        val canTest = !isTestingConnection && trimmedKey.isNotEmpty()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clickable(enabled = canTest) {
                                    isTestingConnection = true
                                    connectionFeedback = null
                                    testScope.launch {
                                        val res = onTestConnection(trimmedKey, selectedModel)
                                        isTestingConnection = false
                                        connectionFeedback = res.fold(
                                            onSuccess = { true to it },
                                            onFailure = { false to (it.message ?: "Connection failed") }
                                        )
                                    }
                                }
                                .padding(horizontal = 16.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (isTestingConnection) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = WaterBlue
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.VerifiedUser,
                                    contentDescription = null,
                                    tint = if (canTest) WaterBlue else TextMuted.copy(alpha = 0.45f),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Text(
                                text = if (isTestingConnection) "Testing Gemini Key..." else "Test API Connection",
                                color = if (canTest) WaterBlue else TextMuted.copy(alpha = 0.50f),
                                fontSize = 15.5.sp,
                                fontWeight = FontWeight.Normal,
                                fontFamily = InterFontFamily
                            )
                        }
                    }

                    connectionFeedback?.let { (isOk, feedbackMsg) ->
                        LiquidFormDivider()
                        val bannerColor = if (isOk) NeonGreen else NeonRed
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (isOk) Icons.Default.CheckCircle else Icons.Default.Warning,
                                contentDescription = null,
                                tint = bannerColor,
                                modifier = Modifier.size(17.dp)
                            )
                            Text(
                                text = feedbackMsg,
                                color = bannerColor,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                fontFamily = InterFontFamily,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Section 2: Google AI Studio Quick Link & Keychain Footnote
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LiquidFormSection(containerColor = groupedCardColor) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 46.dp)
                                .clickable { uriHandler.openUri("https://aistudio.google.com/app/apikey") }
                                .padding(horizontal = 16.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Get a free key at Google AI Studio",
                                color = WaterBlue,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Normal,
                                fontFamily = InterFontFamily
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                contentDescription = null,
                                tint = WaterBlue,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    Text(
                        text = "Your Gemini API key is stored locally on this device and never included in backups or exports. Without a key, Flow AI runs with offline timetable tools.",
                        color = TextSecondary.copy(alpha = 0.82f),
                        fontSize = 12.sp,
                        lineHeight = 16.5.sp,
                        fontFamily = InterFontFamily,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }

                // Section 3: Destructive Key Removal (when configured)
                if (hasSavedKey) {
                    LiquidFormSection(containerColor = groupedCardColor) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clickable { showConfirmRemoveKey = true }
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Text(
                                text = "Remove Stored API Key",
                                color = NeonRed,
                                fontSize = 15.5.sp,
                                fontWeight = FontWeight.Medium,
                                fontFamily = InterFontFamily
                            )
                        }
                    }
                }
            }
        }

        // Morphing Model Picker LiquidGlassMenu
        modelPickerAnchor?.let { anchor ->
            val menuAccent = WaterBlue
            val itemTextStyle = TextStyle(fontSize = 15.5.sp, fontFamily = InterFontFamily)
            val anchorSurface = liquidFormPickerSurfaceColor(menuAccent)
            val anchorBorder = liquidFormPickerBorderColor(menuAccent)
            LiquidGlassMenu(
                expanded = showModelMenu,
                onDismissRequest = { showModelMenu = false },
                anchorBounds = anchor,
                backdrop = sheetGlassBackdrop,
                width = 278.dp,
                cornerRadius = 28.dp,
                anchorSurfaceColor = anchorSurface,
                anchorBorderColor = anchorBorder,
                anchorContent = {
                    LiquidFormPickerPillContent(
                        valueText = selectedModelShortLabel,
                        accentColor = menuAccent
                    )
                },
                onOriginVisibilityChanged = { hidden -> isModelAnchorHidden = hidden },
                onCollapseFinished = { isModelAnchorHidden = false }
            ) {
                modelOptions.forEachIndexed { idx, (id, _, fullLabel) ->
                    val isSelected = selectedModel == id
                    LiquidGlassMenuItem(
                        text = fullLabel,
                        selected = isSelected,
                        textStyle = itemTextStyle,
                        selectedColor = menuAccent,
                        modifier = Modifier.liquidMenuItemReveal(idx),
                        onClick = {
                            selectedModel = id
                            connectionFeedback = null
                            showModelMenu = false
                        }
                    )
                }
            }
        }
    }

    if (showConfirmRemoveKey) {
        LiquidDeleteConfirmationDialog(
            title = "Remove Stored API Key?",
            message = "This removes your saved Gemini API key from this device. You can paste a new key anytime.",
            confirmLabel = "Remove",
            onConfirm = {
                apiKeyText = ""
                onSave(null, selectedModel)
                showConfirmRemoveKey = false
                onDismiss()
            },
            onDismiss = { showConfirmRemoveKey = false }
        )
    }
}

private class AnchorBoundsHolder(var value: Rect? = null)

@Composable
private fun SettingsMenuPillButton(
    text: String,
    tint: Color,
    originHidden: Boolean = false,
    onAnchorBounds: (Rect) -> Unit,
    onClick: () -> Unit
) {
    val pillMotion = rememberLiquidGlassButtonMotion(
        pressLift = 3.dp,
        maxTravel = 9.dp,
        dragResponse = 0.24f,
        stretchAmount = 0.065f,
        glowIntensity = 0.18f,
    )
    Box(
        modifier = Modifier
            .liquidMenuAnchor(onAnchorBounds)
            .graphicsLayer {
                with(pillMotion) { applyTransform() }
                alpha = if (originHidden) 0f else 1f
            }
            .clip(CircleShape)
            .background(tint.copy(alpha = 0.14f))
            .border(0.75.dp, tint.copy(alpha = 0.26f), CircleShape)
            .then(pillMotion.highlightModifier { CircleShape })
            .liquidGlassButtonInput(
                motion = pillMotion,
                enabled = !originHidden,
                consumesDrag = false,
                contentDescription = text,
                onClick = onClick
            )
            .padding(horizontal = 10.dp, vertical = 5.dp)
    ) {
        SettingsMenuPillContent(text = text, tint = tint)
    }
}

@Composable
private fun SettingsMenuPillContent(
    text: String,
    tint: Color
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

