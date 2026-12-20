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
import com.anish18.classflow.core.designsystem.glass.engine.Backdrop
import com.anish18.classflow.core.designsystem.glass.engine.drawBackdrop
import com.anish18.classflow.core.designsystem.glass.engine.effects.blur
import com.anish18.classflow.core.designsystem.glass.engine.effects.lens
import com.anish18.classflow.core.designsystem.glass.engine.effects.vibrancy
import com.anish18.classflow.core.designsystem.glass.engine.effects.runtimeShaderEffect
import com.anish18.classflow.core.designsystem.glass.engine.highlight.Highlight
import com.anish18.classflow.core.designsystem.glass.engine.backdrops.rememberCombinedBackdrop
import com.anish18.classflow.core.designsystem.glass.engine.backdrops.rememberLayerBackdrop
import com.anish18.classflow.core.designsystem.glass.engine.backdrops.layerBackdrop
import com.anish18.classflow.core.designsystem.glass.shapes.RoundedRectangle
import com.anish18.classflow.core.designsystem.glass.shapes.Capsule
import com.anish18.classflow.core.designsystem.glass.engine.drawPlainBackdrop
import com.anish18.classflow.core.designsystem.glass.engine.shadow.Shadow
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

internal class AnchorBoundsHolder(var value: Rect? = null)
