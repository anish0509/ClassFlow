package com.anish18.classflow.features.settings

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.ManagedActivityResultLauncher
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.QrCode
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScanner
import com.anish18.classflow.core.data.model.Holiday
import com.anish18.classflow.core.data.model.Semester
import com.anish18.classflow.core.designsystem.components.AddSemesterLiquidDialog
import com.anish18.classflow.core.designsystem.components.LiquidAlertAction
import com.anish18.classflow.core.designsystem.components.LiquidAlertActionRole
import com.anish18.classflow.core.designsystem.components.LiquidAlertDialog
import com.anish18.classflow.core.designsystem.components.LiquidButton
import com.anish18.classflow.core.designsystem.components.LiquidDeleteConfirmationDialog
import com.anish18.classflow.core.designsystem.components.LiquidDialog
import com.anish18.classflow.core.designsystem.components.LiquidDialogButton
import com.anish18.classflow.core.designsystem.components.LiquidFormDivider
import com.anish18.classflow.core.designsystem.components.LiquidFormSection
import com.anish18.classflow.core.designsystem.components.LiquidSheetActionPill
import com.anish18.classflow.core.designsystem.components.LocalBackdrop
import com.anish18.classflow.core.designsystem.components.LocalLiquidDialogDismiss
import com.anish18.classflow.core.designsystem.components.LocalLiquidGlassBackdrop
import com.anish18.classflow.core.designsystem.components.glassSheetBackground
import com.anish18.classflow.core.designsystem.components.liquidIosGroupedCardColor
import com.anish18.classflow.core.designsystem.glass.agsl.LiquidGlassBackdrop
import com.anish18.classflow.core.designsystem.glass.engine.Backdrop
import com.anish18.classflow.core.designsystem.theme.InterFontFamily
import com.anish18.classflow.core.designsystem.theme.NeonBlue
import com.anish18.classflow.core.designsystem.theme.NeonGreen
import com.anish18.classflow.core.designsystem.theme.NeonRed
import com.anish18.classflow.core.designsystem.theme.TextPrimary
import com.anish18.classflow.core.designsystem.theme.TextSecondary
import com.anish18.classflow.core.designsystem.theme.ThemeState
import com.anish18.classflow.core.designsystem.theme.WaterBlue
import com.anish18.classflow.features.holidays.AddHolidayLiquidDialog

@Composable
internal fun SettingsDialogsHost(
    viewModel: SettingsViewModel,
    combinedMainBackdrop: Backdrop,
    liquidMainBackdrop: LiquidGlassBackdrop,
    semesters: List<Semester>,
    activeSemester: Semester?,
    holidays: List<Holiday>,
    geminiApiKey: String?,
    geminiModel: String,
    autoBackupEnabled: Boolean,
    autoBackupFolderUri: String?,
    lastAutoBackupAt: Long,
    liveScanner: GmsBarcodeScanner,
    qrImagePickerLauncher: ManagedActivityResultLauncher<String, Uri?>,
    jsonFilePickerLauncher: ManagedActivityResultLauncher<Array<String>, Uri?>,
    backupFolderPickerLauncher: ManagedActivityResultLauncher<Uri?, Uri?>,
    handleQrPayload: (String) -> Unit,
    showGeminiDialog: Boolean,
    onDismissGemini: () -> Unit,
    showHolidayManagerDialog: Boolean,
    onDismissHolidayManager: () -> Unit,
    showSemesterSelectDialog: Boolean,
    onDismissSemesterSelect: () -> Unit,
    showAddDialog: Boolean,
    onOpenAddSemester: () -> Unit,
    onDismissAddSemester: () -> Unit,
    selectedSemesterToEdit: Semester?,
    showEditSemesterDialog: Boolean,
    onEditSemester: (Semester) -> Unit,
    onDismissEditSemester: () -> Unit,
    selectedSemesterToDelete: Semester?,
    showDeleteSemesterWarning: Boolean,
    onRequestDeleteSemester: (Semester) -> Unit,
    onDismissDeleteSemester: () -> Unit,
    showClearDataDialog: Boolean,
    onDismissClearData: () -> Unit,
    showShareDialog: Boolean,
    onDismissShare: () -> Unit,
    onShowQrFromShare: (Bitmap) -> Unit,
    showImportDialog: Boolean,
    onDismissImport: () -> Unit,
    showQrCodeDisplay: Boolean,
    qrBitmap: Bitmap?,
    onDismissQrDisplay: () -> Unit,
    showDndPermissionDialog: Boolean,
    onDismissDndPermission: () -> Unit,
    showAutoBackupDialog: Boolean,
    onDismissAutoBackup: () -> Unit,
    showRestoreConfirmDialog: Boolean,
    pendingRestorePayload: String?,
    pendingRestoreSourceLabel: String,
    onDismissRestoreConfirm: () -> Unit
) {
    val context = LocalContext.current
    val IosBlue = SettingsIosColors.Blue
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
            onDismiss = { onDismissGemini() }
        )

        if (showHolidayManagerDialog) {
            AddHolidayLiquidDialog(
                visible = true,
                holidays = holidays,
                onDismissRequest = { onDismissHolidayManager() },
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

        // Manage Semesters Sheet (ClassFlow SemestersManageSheet)
        LiquidDialog(
            visible = showSemesterSelectDialog,
            onDismissRequest = { onDismissSemesterSelect() },
            title = null,
            dialogHeight = 9999.dp,
            topGap = 10.dp,
            cornerRadius = 32.dp,
            avoidNavBar = true,
            showDragHandle = true,
            containerColor = glassSheetBackground(),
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
                        onClick = { onOpenAddSemester() },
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
                                            onEditSemester(semester)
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
                                                    onEditSemester(semester)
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
                                                    onRequestDeleteSemester(semester)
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
            onDismissRequest = { onDismissAddSemester() },
            onCreateSemester = { name, startDate, endDate ->
                viewModel.addSemester(name, startDate, endDate)
            },
            onSaveSemester = { name, startDate, endDate, isActive ->
                viewModel.addSemester(name, startDate, endDate, isActive)
            }
        )

        // Edit Semester Dialog (ClassFlow AddSemesterDialog(editingSemester:) modal form sheet)
        AddSemesterLiquidDialog(
            visible = showEditSemesterDialog && selectedSemesterToEdit != null,
            onDismissRequest = {
                onDismissEditSemester()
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
                onDismissEditSemester()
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
                        onDismissDeleteSemester()
                    },
                    onDismiss = {
                        onDismissDeleteSemester()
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
                onDismiss = { onDismissClearData() }
            )
        }
        // Unified Share Timetable Dialog
        LiquidDialog(
            visible = showShareDialog,
            onDismissRequest = { onDismissShare() },
            title = "Share Timetable",
            containerColor = glassSheetBackground(),
            solidContainer = true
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
                                    onShowQrFromShare(qrBmp)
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
                                onDismissShare()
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
            onDismissRequest = { onDismissImport() },
            title = "Import Timetable",
            containerColor = glassSheetBackground(),
            solidContainer = true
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
                            onDismissImport()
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
                            onDismissImport()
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
                            onDismissImport()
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
            onDismissRequest = { onDismissQrDisplay() },
            title = "Semester QR Code",
            containerColor = glassSheetBackground(),
            solidContainer = true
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
            onDismissRequest = { onDismissDndPermission() },
            title = "Do Not Disturb Access",
            containerColor = glassSheetBackground(),
            solidContainer = true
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
                        onClick = { onDismissDndPermission() },
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    )
                    LiquidDialogButton(
                        text = "Grant Access",
                        onClick = {
                            onDismissDndPermission()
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

        // Combined Auto-Backup (.cf1) Mirror Folder & Snapshot Alert (ClassFlow .alert)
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
                                if (ok) onDismissAutoBackup()
                            }
                        }
                    ),
                    LiquidAlertAction(
                        label = "Cancel",
                        role = LiquidAlertActionRole.Cancel,
                        onClick = {}
                    )
                ),
                onDismiss = onDismissAutoBackup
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
                    onDismissRestoreConfirm()
                    if (!payload.isNullOrBlank()) {
                        viewModel.restoreBackup(payload) { success ->
                            val msg = if (success) "Backup imported successfully!" else "Invalid or corrupted backup data."
                            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                        }
                    }
                },
                onDismiss = {
                    onDismissRestoreConfirm()
                }
            )
        }
    }
}
