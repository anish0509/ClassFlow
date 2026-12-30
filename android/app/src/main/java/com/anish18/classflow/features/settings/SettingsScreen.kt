package com.anish18.classflow.features.settings

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.IntOffset
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import com.google.mlkit.vision.common.InputImage
import com.anish18.classflow.core.data.model.Semester
import com.anish18.classflow.core.designsystem.components.LocalBackdrop
import com.anish18.classflow.core.designsystem.components.toLiquidGlassBackdrop
import com.anish18.classflow.core.designsystem.glass.engine.backdrops.rememberCombinedBackdrop
import com.anish18.classflow.core.designsystem.glass.engine.backdrops.rememberLayerBackdrop
import kotlinx.coroutines.launch

enum class SettingsPage {
    MAIN,
    NOTIFICATIONS,
    APPEARANCE,
    WIDGETS,
    LICENSES,
    PRIVACY
}

internal object SettingsIosColors {
    val Red = Color(0xFFFF3B30)
    val Orange = Color(0xFFFF9500)
    val Green = Color(0xFF34C759)
    val Blue = Color(0xFF007AFF)
    val Teal = Color(0xFF30B0C7)
    val Indigo = Color(0xFF5856D6)
    val Gray = Color(0xFF8E8E93)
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
    var showClearDataDialog by remember { mutableStateOf(false) }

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
                prefs.edit { putBoolean("notification_permission_prompted", true) }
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
                    val inputImage = InputImage.fromBitmap(bitmap, 0)
                    val scanner = BarcodeScanning.getClient(
                        BarcodeScannerOptions.Builder()
                            .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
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
            SettingsPage.MAIN -> SettingsMainPageContent(
                modifier = modifier,
                isCurrentPage = currentPage == SettingsPage.MAIN,
                isAnyMainDialogOpen = isAnyMainDialogOpen,
                viewModel = viewModel,
                semesters = semesters,
                activeSemester = activeSemester,
                holidays = holidays,
                geminiApiKey = geminiApiKey,
                notificationsEnabled = notificationsEnabled,
                classReminderBuffer = classReminderBuffer,
                autoBackupEnabled = autoBackupEnabled,
                autoBackupFolderUri = autoBackupFolderUri,
                lastAutoBackupAt = lastAutoBackupAt,
                searchQuery = searchQuery,
                statusBarHeight = statusBarHeight,
                mainScrollState = mainScrollState,
                screenBackdrop = screenBackdrop,
                mainContentBackdrop = mainContentBackdrop,
                combinedMainBackdrop = combinedMainBackdrop,
                liquidMainBackdrop = liquidMainBackdrop,
                liveScanner = liveScanner,
                qrImagePickerLauncher = qrImagePickerLauncher,
                jsonFilePickerLauncher = jsonFilePickerLauncher,
                handleQrPayload = handleQrPayload,
                onSearchResultSelected = onSearchResultSelected,
                onNavigateToPage = { currentPage = it },
                onNavigateToHelp = onNavigateToHelp,
                onNavigateToAbout = onNavigateToAbout,
                onShowQrBitmap = { bmp ->
                    qrBitmap = bmp
                    showQrCodeDisplay = true
                },
                onOpenSemesterSelect = { showSemesterSelectDialog = true },
                onOpenAddSemester = { showAddDialog = true },
                onOpenHolidayManager = { showHolidayManagerDialog = true },
                onOpenGeminiDialog = { showGeminiDialog = true },
                onOpenShareDialog = { showShareDialog = true },
                onOpenImportDialog = { showImportDialog = true },
                onOpenAutoBackupDialog = { showAutoBackupDialog = true },
                onOpenClearDataDialog = { showClearDataDialog = true }
            )

            SettingsPage.NOTIFICATIONS -> SettingsNotificationsSubPage(
                modifier = modifier,
                isCurrentPage = currentPage == SettingsPage.NOTIFICATIONS,
                viewModel = viewModel,
                statusBarHeight = statusBarHeight,
                screenBackdrop = screenBackdrop,
                notificationsEnabled = notificationsEnabled,
                classReminderBuffer = classReminderBuffer,
                classBufferOptions = classBufferOptions,
                taskReminderEnabled = taskReminderEnabled,
                taskReminderBuffer = taskReminderBuffer,
                taskBufferOptions = taskBufferOptions,
                examReminderEnabled = examReminderEnabled,
                liveClassNotificationEnabled = liveClassNotificationEnabled,
                requestNotificationPermissionIfFirstTime = requestNotificationPermissionIfFirstTime,
                onBack = { currentPage = SettingsPage.MAIN }
            )

            SettingsPage.APPEARANCE -> SettingsAppearanceSubPage(
                modifier = modifier,
                isCurrentPage = currentPage == SettingsPage.APPEARANCE,
                viewModel = viewModel,
                statusBarHeight = statusBarHeight,
                screenBackdrop = screenBackdrop,
                onBack = { currentPage = SettingsPage.MAIN }
            )

            SettingsPage.WIDGETS -> SettingsWidgetsSubPage(
                modifier = modifier,
                isCurrentPage = currentPage == SettingsPage.WIDGETS,
                statusBarHeight = statusBarHeight,
                screenBackdrop = screenBackdrop,
                classes = classes,
                courses = courses,
                tasks = tasks,
                holidays = holidays,
                onBack = { currentPage = SettingsPage.MAIN }
            )

            SettingsPage.LICENSES -> SettingsLicensesSubPage(
                modifier = modifier,
                isCurrentPage = currentPage == SettingsPage.LICENSES,
                statusBarHeight = statusBarHeight,
                screenBackdrop = screenBackdrop,
                onBack = { currentPage = SettingsPage.MAIN }
            )

            SettingsPage.PRIVACY -> SettingsPrivacySubPage(
                modifier = modifier,
                isCurrentPage = currentPage == SettingsPage.PRIVACY,
                statusBarHeight = statusBarHeight,
                screenBackdrop = screenBackdrop,
                onBack = { currentPage = SettingsPage.MAIN }
            )
        }
    }

    SettingsDialogsHost(
        viewModel = viewModel,
        combinedMainBackdrop = combinedMainBackdrop,
        liquidMainBackdrop = liquidMainBackdrop,
        semesters = semesters,
        activeSemester = activeSemester,
        holidays = holidays,
        geminiApiKey = geminiApiKey,
        geminiModel = geminiModel,
        autoBackupEnabled = autoBackupEnabled,
        autoBackupFolderUri = autoBackupFolderUri,
        lastAutoBackupAt = lastAutoBackupAt,
        liveScanner = liveScanner,
        qrImagePickerLauncher = qrImagePickerLauncher,
        jsonFilePickerLauncher = jsonFilePickerLauncher,
        backupFolderPickerLauncher = backupFolderPickerLauncher,
        handleQrPayload = handleQrPayload,
        showGeminiDialog = showGeminiDialog,
        onDismissGemini = { showGeminiDialog = false },
        showHolidayManagerDialog = showHolidayManagerDialog,
        onDismissHolidayManager = { showHolidayManagerDialog = false },
        showSemesterSelectDialog = showSemesterSelectDialog,
        onDismissSemesterSelect = { showSemesterSelectDialog = false },
        showAddDialog = showAddDialog,
        onOpenAddSemester = { showAddDialog = true },
        onDismissAddSemester = { showAddDialog = false },
        selectedSemesterToEdit = selectedSemesterToEdit,
        showEditSemesterDialog = showEditSemesterDialog,
        onEditSemester = { semester ->
            selectedSemesterToEdit = semester
            showEditSemesterDialog = true
        },
        onDismissEditSemester = {
            showEditSemesterDialog = false
            selectedSemesterToEdit = null
        },
        selectedSemesterToDelete = selectedSemesterToDelete,
        showDeleteSemesterWarning = showDeleteSemesterWarning,
        onRequestDeleteSemester = { semester ->
            selectedSemesterToDelete = semester
            showDeleteSemesterWarning = true
        },
        onDismissDeleteSemester = {
            selectedSemesterToDelete = null
            showDeleteSemesterWarning = false
        },
        showClearDataDialog = showClearDataDialog,
        onDismissClearData = { showClearDataDialog = false },
        showShareDialog = showShareDialog,
        onDismissShare = { showShareDialog = false },
        onShowQrFromShare = { bmp ->
            qrBitmap = bmp
            showShareDialog = false
            showQrCodeDisplay = true
        },
        showImportDialog = showImportDialog,
        onDismissImport = { showImportDialog = false },
        showQrCodeDisplay = showQrCodeDisplay,
        qrBitmap = qrBitmap,
        onDismissQrDisplay = { showQrCodeDisplay = false },
        showDndPermissionDialog = showDndPermissionDialog,
        onDismissDndPermission = { showDndPermissionDialog = false },
        showAutoBackupDialog = showAutoBackupDialog,
        onDismissAutoBackup = { showAutoBackupDialog = false },
        showRestoreConfirmDialog = showRestoreConfirmDialog,
        pendingRestorePayload = pendingRestorePayload,
        pendingRestoreSourceLabel = pendingRestoreSourceLabel,
        onDismissRestoreConfirm = {
            showRestoreConfirmDialog = false
            pendingRestorePayload = null
        }
    )
}
