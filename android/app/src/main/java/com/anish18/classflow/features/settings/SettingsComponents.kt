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

/**
 * Shared notification buffer/lead-time row with an iOS pill trigger that morphs directly
 * into a Liquid Glass time selection menu.
 */
@Composable
internal fun NotificationTimePickerRow(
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
    var selectedIndex by remember { mutableIntStateOf(initialIndex) }
    
    // Reset selectedIndex when picker becomes visible
    LaunchedEffect(visible) {
        if (visible) {
            selectedIndex = initialIndex
        }
    }

    LiquidDialog(
        visible = visible,
        onDismissRequest = onDismiss,
        title = title,
        containerColor = liquidIosSheetBackground(),
        solidContainer = true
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
internal fun SettingsMenuPillButton(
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
internal fun SettingsMenuPillContent(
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

