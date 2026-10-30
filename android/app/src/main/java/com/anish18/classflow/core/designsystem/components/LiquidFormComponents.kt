package com.anish18.classflow.core.designsystem.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.UnfoldMore
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anish18.classflow.core.designsystem.theme.InterFontFamily
import com.anish18.classflow.core.designsystem.theme.NeonOrange
import com.anish18.classflow.core.designsystem.theme.NeonRed
import com.anish18.classflow.core.designsystem.theme.TextMuted
import com.anish18.classflow.core.designsystem.theme.TextPrimary
import com.anish18.classflow.core.designsystem.theme.TextSecondary
import com.anish18.classflow.core.designsystem.theme.ThemeState
import com.anish18.classflow.core.designsystem.theme.WaterBlue

data class IosCourseColorSwatch(
    val hex: String,
    val name: String
)

val IosCourseColors = listOf(
    IosCourseColorSwatch("#8FD8EC", "Sky Blue"),
    IosCourseColorSwatch("#C3B1E1", "Lavender"),
    IosCourseColorSwatch("#2DD4BF", "Teal"),
    IosCourseColorSwatch("#A78BFA", "Violet"),
    IosCourseColorSwatch("#EC4899", "Pink"),
    IosCourseColorSwatch("#06B6D4", "Cyan"),
    IosCourseColorSwatch("#F97316", "Orange"),
    IosCourseColorSwatch("#10B981", "Emerald"),
    IosCourseColorSwatch("#EF4444", "Red"),
    IosCourseColorSwatch("#8B5CF6", "Purple")
)

fun parseCourseColorSafe(hex: String?, fallback: Color = Color(0xFF8FD8EC)): Color {
    if (hex.isNullOrBlank()) return fallback
    return try {
        Color(android.graphics.Color.parseColor(hex))
    } catch (_: Exception) {
        fallback
    }
}

/**
 * 1:1 iOS Modal Form Sheet Header:
 * Left circular glass `✕` button, centered bold title, right circular `✓` or text action button.
 */
@Composable
fun LiquidSheetTopBar(
    title: String,
    onCancel: () -> Unit,
    onConfirm: () -> Unit,
    canConfirm: Boolean,
    confirmText: String? = null,
    modifier: Modifier = Modifier
) {
    val isDark = ThemeState.isDark
    val haptic = LocalHapticFeedback.current
    val glassFill = if (isDark) Color.White.copy(alpha = 0.11f) else Color.White.copy(alpha = 0.88f)
    val glassBorder = if (isDark) Color.White.copy(alpha = 0.20f) else Color.Black.copy(alpha = 0.08f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(top = 2.dp, bottom = 10.dp)
    ) {
        // Left: Circular glass Dismiss (`✕`)
        Surface(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .size(36.dp)
                .clip(CircleShape)
                .clickable {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onCancel()
                },
            shape = CircleShape,
            color = glassFill,
            border = BorderStroke(0.75.dp, glassBorder)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Cancel",
                    tint = TextPrimary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        // Center: Sheet Title
        Text(
            text = title,
            color = TextPrimary,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = InterFontFamily,
            letterSpacing = (-0.3).sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 56.dp)
        )

        // Right: Circular glass Checkmark (`✓`) or pill confirm label
        if (confirmText == null) {
            Surface(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .size(36.dp)
                    .clip(CircleShape)
                    .clickable(enabled = canConfirm) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onConfirm()
                    },
                shape = CircleShape,
                color = if (canConfirm) WaterBlue else glassFill,
                border = BorderStroke(
                    width = 0.75.dp,
                    color = if (canConfirm) WaterBlue else glassBorder
                )
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "Save",
                        tint = if (canConfirm) Color.White else TextSecondary.copy(alpha = 0.40f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        } else {
            Surface(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .clip(CircleShape)
                    .clickable(enabled = canConfirm) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onConfirm()
                    },
                shape = CircleShape,
                color = if (canConfirm) WaterBlue else glassFill,
                border = BorderStroke(
                    width = 0.75.dp,
                    color = if (canConfirm) WaterBlue else glassBorder
                )
            ) {
                Text(
                    text = confirmText,
                    color = if (canConfirm) Color.White else TextSecondary.copy(alpha = 0.45f),
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = InterFontFamily,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                )
            }
        }
    }
}

/**
 * 1:1 iOS Inset Grouped Form Section container with uppercase header label.
 */
@Composable
fun LiquidFormSection(
    header: String? = null,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val isDark = ThemeState.isDark
    val cardFill = if (isDark) Color.White.copy(alpha = 0.085f) else Color.White.copy(alpha = 0.96f)
    val cardBorder = if (isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.07f)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (!header.isNullOrBlank()) {
            Text(
                text = header.uppercase(),
                color = TextSecondary.copy(alpha = 0.78f),
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.6.sp,
                fontFamily = InterFontFamily,
                modifier = Modifier.padding(start = 14.dp)
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(cardFill)
                .border(0.75.dp, cardBorder, RoundedCornerShape(20.dp)),
            content = content
        )
    }
}

@Composable
fun LiquidFormDivider(modifier: Modifier = Modifier) {
    val isDark = ThemeState.isDark
    HorizontalDivider(
        modifier = modifier.padding(start = 16.dp),
        thickness = 0.55.dp,
        color = if (isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.07f)
    )
}

/**
 * Borderless iOS Form text row (`TextField` or `LabeledContent` with trailing input).
 */
@Composable
fun LiquidFormTextRow(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    label: String? = null,
    singleLine: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else 4,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    showClearButton: Boolean = true
) {
    val isDark = ThemeState.isDark
    val textAlign = if (label != null) TextAlign.End else TextAlign.Start
    val textStyle = TextStyle(
        color = TextPrimary,
        fontSize = 15.5.sp,
        fontWeight = FontWeight.Normal,
        fontFamily = InterFontFamily,
        textAlign = textAlign
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 46.dp)
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = if (singleLine) Alignment.CenterVertically else Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (label != null) {
            Text(
                text = label,
                color = TextPrimary,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.Normal,
                fontFamily = InterFontFamily,
                modifier = Modifier.padding(end = 6.dp)
            )
        }

        Box(modifier = Modifier.weight(1f)) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    color = TextMuted.copy(alpha = 0.72f),
                    fontSize = 15.sp,
                    fontFamily = InterFontFamily,
                    textAlign = textAlign,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = singleLine,
                minLines = minLines,
                maxLines = maxLines,
                keyboardOptions = keyboardOptions,
                cursorBrush = SolidColor(WaterBlue),
                textStyle = textStyle,
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (showClearButton && value.isNotEmpty() && singleLine) {
            Box(
                modifier = Modifier
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(if (isDark) Color.White.copy(alpha = 0.16f) else Color.Black.copy(alpha = 0.12f))
                    .clickable { onValueChange("") },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Clear",
                    tint = TextSecondary,
                    modifier = Modifier.size(11.dp)
                )
            }
        }
    }
}

/**
 * Interactive iOS Picker Row (`Title` left, selected pill / menu value + chevron right).
 */
@Composable
fun LiquidFormPickerRow(
    title: String,
    valueText: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingDotColor: Color? = null,
    accentColor: Color = TextSecondary,
    dropdownExpanded: Boolean = false,
    onDismissDropdown: () -> Unit = {},
    dropdownContent: @Composable ColumnScope.() -> Unit = {}
) {
    val isDark = ThemeState.isDark
    val menuContainerColor = if (isDark) Color(0xFF242428) else Color(0xFFFDFDFF)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 46.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            color = TextPrimary,
            fontSize = 15.5.sp,
            fontWeight = FontWeight.Normal,
            fontFamily = InterFontFamily
        )

        Box {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (leadingDotColor != null) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(leadingDotColor)
                    )
                }
                Text(
                    text = valueText,
                    color = accentColor,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    fontFamily = InterFontFamily,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Icon(
                    imageVector = Icons.Default.UnfoldMore,
                    contentDescription = null,
                    tint = TextSecondary.copy(alpha = 0.72f),
                    modifier = Modifier.size(15.dp)
                )
            }

            MaterialTheme(
                colorScheme = MaterialTheme.colorScheme.copy(surface = menuContainerColor),
                shapes = MaterialTheme.shapes.copy(extraSmall = RoundedCornerShape(18.dp))
            ) {
                DropdownMenu(
                    expanded = dropdownExpanded,
                    onDismissRequest = onDismissDropdown,
                    modifier = Modifier.background(menuContainerColor)
                ) {
                    dropdownContent()
                }
            }
        }
    }
}

/**
 * Interactive Date / Time Pill Row with iOS inline-expanding wheel container support.
 */
@Composable
fun LiquidFormScheduleValueRow(
    title: String,
    formattedValue: String,
    isExpanded: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    expandedContent: @Composable () -> Unit
) {
    val isDark = ThemeState.isDark
    val pillBg = if (isExpanded) {
        WaterBlue.copy(alpha = 0.16f)
    } else if (isDark) {
        Color.White.copy(alpha = 0.10f)
    } else {
        Color.Black.copy(alpha = 0.06f)
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 46.dp)
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = title,
                color = TextPrimary,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.Normal,
                fontFamily = InterFontFamily
            )

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(pillBg)
                    .padding(horizontal = 11.dp, vertical = 6.dp)
            ) {
                Text(
                    text = formattedValue,
                    color = if (isExpanded) WaterBlue else TextPrimary,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Medium,
                    fontFamily = InterFontFamily
                )
            }
        }

        AnimatedVisibility(
            visible = isExpanded,
            enter = expandVertically(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) + fadeIn(tween(220)),
            exit = shrinkVertically(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) + fadeOut(tween(180))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                expandedContent()
            }
        }
    }
}

@Composable
fun LiquidFormToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            color = TextPrimary,
            fontSize = 15.5.sp,
            fontWeight = FontWeight.Normal,
            fontFamily = InterFontFamily,
            modifier = Modifier.weight(1f).padding(end = 12.dp)
        )
        LiquidToggle(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}

@Composable
fun LiquidFormAlertRow(
    message: String,
    isError: Boolean = false,
    modifier: Modifier = Modifier
) {
    val tint = if (isError) NeonRed else NeonOrange
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = Icons.Default.Warning,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = message,
            color = tint,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            fontFamily = InterFontFamily
        )
    }
}

@Composable
fun LiquidFormDestructiveRow(
    text: String,
    icon: ImageVector = Icons.Default.Delete,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = NeonRed,
            modifier = Modifier.size(17.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = text,
            color = NeonRed,
            fontSize = 15.5.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = InterFontFamily
        )
    }
}

@Composable
fun LiquidCourseColorSelectorRow(
    selectedHex: String,
    onSelectHex: (String) -> Unit,
    swatchSize: Dp = 32.dp,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IosCourseColors.forEach { swatch ->
            val color = parseCourseColorSafe(swatch.hex)
            val isSelected = selectedHex.equals(swatch.hex, ignoreCase = true)
            Box(
                modifier = Modifier
                    .size(swatchSize)
                    .shadow(
                        elevation = if (isSelected) 6.dp else 2.dp,
                        shape = CircleShape,
                        spotColor = color.copy(alpha = 0.5f)
                    )
                    .clip(CircleShape)
                    .background(color)
                    .border(
                        width = if (isSelected) 2.5.dp else 0.dp,
                        color = if (isSelected) TextPrimary else Color.Transparent,
                        shape = CircleShape
                    )
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelectHex(swatch.hex)
                    }
            )
        }
    }
}
