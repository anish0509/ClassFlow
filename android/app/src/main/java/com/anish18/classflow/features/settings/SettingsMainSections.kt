package com.anish18.classflow.features.settings

import android.widget.Toast
import androidx.activity.compose.ManagedActivityResultLauncher
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalOverscrollConfiguration
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScanner
import com.anish18.classflow.R
import com.anish18.classflow.core.data.model.Holiday
import com.anish18.classflow.core.data.model.Semester
import com.anish18.classflow.core.designsystem.components.LiquidToggle
import com.anish18.classflow.core.designsystem.components.rememberInlineLargeTitleState
import com.anish18.classflow.core.designsystem.glass.agsl.LiquidGlassBackdrop
import com.anish18.classflow.core.designsystem.glass.agsl.components.LiquidGlassMenu
import com.anish18.classflow.core.designsystem.glass.agsl.components.LiquidGlassMenuDivider
import com.anish18.classflow.core.designsystem.glass.agsl.components.LiquidGlassMenuItem
import com.anish18.classflow.core.designsystem.glass.agsl.components.liquidMenuItemReveal
import com.anish18.classflow.core.designsystem.glass.engine.Backdrop
import com.anish18.classflow.core.designsystem.glass.engine.backdrops.LayerBackdrop
import com.anish18.classflow.core.designsystem.glass.engine.backdrops.layerBackdrop
import com.anish18.classflow.core.designsystem.layout.LocalClassFlowLayoutSpec
import com.anish18.classflow.core.designsystem.layout.responsiveMaxWidth
import com.anish18.classflow.core.designsystem.theme.InterFontFamily
import com.anish18.classflow.core.designsystem.theme.TextPrimary
import com.anish18.classflow.core.designsystem.theme.ThemeState
import com.anish18.classflow.core.sync.AutoBackupManager
import android.graphics.Bitmap

@Composable
internal fun SettingsMainPageContent(
    modifier: Modifier,
    isCurrentPage: Boolean,
    isAnyMainDialogOpen: Boolean,
    viewModel: SettingsViewModel,
    semesters: List<Semester>,
    activeSemester: Semester?,
    holidays: List<Holiday>,
    geminiApiKey: String?,
    notificationsEnabled: Boolean,
    classReminderBuffer: Int,
    autoBackupEnabled: Boolean,
    autoBackupFolderUri: String?,
    lastAutoBackupAt: Long,
    searchQuery: String,
    statusBarHeight: Dp,
    mainScrollState: LazyListState,
    screenBackdrop: Backdrop,
    mainContentBackdrop: LayerBackdrop,
    combinedMainBackdrop: Backdrop,
    liquidMainBackdrop: LiquidGlassBackdrop,
    liveScanner: GmsBarcodeScanner,
    qrImagePickerLauncher: ManagedActivityResultLauncher<String, android.net.Uri?>,
    jsonFilePickerLauncher: ManagedActivityResultLauncher<Array<String>, android.net.Uri?>,
    handleQrPayload: (String) -> Unit,
    onSearchResultSelected: () -> Unit,
    onNavigateToPage: (SettingsPage) -> Unit,
    onNavigateToHelp: () -> Unit,
    onNavigateToAbout: () -> Unit,
    onShowQrBitmap: (Bitmap) -> Unit,
    onOpenSemesterSelect: () -> Unit,
    onOpenAddSemester: () -> Unit,
    onOpenHolidayManager: () -> Unit,
    onOpenGeminiDialog: () -> Unit,
    onOpenShareDialog: () -> Unit,
    onOpenImportDialog: () -> Unit,
    onOpenAutoBackupDialog: () -> Unit,
    onOpenClearDataDialog: () -> Unit
) {
    val context = LocalContext.current
    val IosRed = SettingsIosColors.Red
    val IosOrange = SettingsIosColors.Orange
    val IosGreen = SettingsIosColors.Green
    val IosBlue = SettingsIosColors.Blue
    val IosTeal = SettingsIosColors.Teal
    val IosIndigo = SettingsIosColors.Indigo
    val IosGray = SettingsIosColors.Gray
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

    LaunchedEffect(isCurrentPage) {
        if (!isCurrentPage) {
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
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        val q = searchQuery.trim().lowercase()
        val showAll = q.isEmpty()
        val headerState = rememberInlineLargeTitleState(mainScrollState)
        val scrollEdgeProgress = headerState.scrollEdgeProgress
        val navTitleVisible = headerState.navTitleVisible
        val mainNeedsCapture = isCurrentPage && (
            scrollEdgeProgress > 0.001f ||
                isSemesterMenuMounted || isShareMenuMounted || isImportMenuMounted ||
                isAnyMainDialogOpen
            )

        @OptIn(ExperimentalFoundationApi::class)
        CompositionLocalProvider(
            LocalOverscrollConfiguration provides null
        ) {
            val layoutSpec = LocalClassFlowLayoutSpec.current
            val imeBottom = WindowInsets.ime.asPaddingValues().calculateBottomPadding()
            LazyColumn(
                state = mainScrollState,
                modifier = modifier
                    .responsiveMaxWidth(layoutSpec.contentMaxWidth)
                    .fillMaxHeight()
                    .layerBackdrop(mainContentBackdrop, captureEnabled = mainNeedsCapture),
                contentPadding = PaddingValues(
                    top = statusBarHeight + 10.dp,
                    bottom = if (imeBottom > 0.dp) imeBottom + 70.dp else layoutSpec.bottomScrollPadding,
                    start = layoutSpec.horizontalPadding,
                    end = layoutSpec.horizontalPadding
                ),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item(key = "settings_navigation_title") {
                    Text(
                        text = "Settings",
                        fontSize = layoutSpec.largeTitleFontSize,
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
                                                onOpenAddSemester()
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
                                                    onOpenSemesterSelect()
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
                                onClick = { onOpenAddSemester() }
                            )
                            IosSettingDivider()
                            SettingItem(
                                iconRes = R.drawable.ic_holiday,
                                iconBgColor = IosGreen,
                                title = "Academic Holidays",
                                statusValue = if (holidays.isEmpty()) "None" else "${holidays.size}",
                                statusColor = if (holidays.isEmpty()) Color(0xFF8E8E93) else IosGreen,
                                onClick = { onOpenHolidayManager() }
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
                                onClick = { onOpenGeminiDialog() }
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
                                onClick = { onNavigateToPage(SettingsPage.NOTIFICATIONS) }
                            )
                            IosSettingDivider()
                            SettingItem(
                                iconRes = if (ThemeState.isDark) R.drawable.ic_settings_moon else R.drawable.ic_settings_sun,
                                iconBgColor = IosIndigo,
                                title = "Appearance",
                                statusValue = if (ThemeState.isDark) "Dark" else "Light",
                                onClick = { onNavigateToPage(SettingsPage.APPEARANCE) }
                            )
                            IosSettingDivider()
                            SettingItem(
                                iconRes = R.drawable.ic_settings_widgets,
                                iconBgColor = IosOrange,
                                title = "Widgets",
                                statusValue = "2 Widgets",
                                statusColor = IosOrange,
                                onClick = { onNavigateToPage(SettingsPage.WIDGETS) }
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
                                                        onShowQrBitmap(qrBmp)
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
                                onClick = { onOpenAutoBackupDialog() },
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
                                onClick = { onOpenClearDataDialog() }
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
                                onClick = { onNavigateToPage(SettingsPage.LICENSES) }
                            )
                            IosSettingDivider()
                            SettingItem(
                                iconRes = R.drawable.ic_settings_shield,
                                iconBgColor = IosGreen,
                                title = "Privacy Policy",
                                onClick = { onNavigateToPage(SettingsPage.PRIVACY) }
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
                                item {
                                    SettingsSearchResultsSection(
                                        searchQuery = searchQuery,
                                        q = q,
                                        viewModel = viewModel,
                                        onSearchResultSelected = onSearchResultSelected,
                                        onNavigateToPage = onNavigateToPage,
                                        onNavigateToHelp = onNavigateToHelp,
                                        onNavigateToAbout = onNavigateToAbout,
                                        onOpenSemesterSelect = onOpenSemesterSelect,
                                        onOpenAddSemester = onOpenAddSemester,
                                        onOpenHolidayManager = onOpenHolidayManager,
                                        onOpenGeminiDialog = onOpenGeminiDialog,
                                        onOpenShareDialog = onOpenShareDialog,
                                        onOpenImportDialog = onOpenImportDialog,
                                        onOpenAutoBackupDialog = onOpenAutoBackupDialog,
                                        onOpenClearDataDialog = onOpenClearDataDialog
                                    )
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
