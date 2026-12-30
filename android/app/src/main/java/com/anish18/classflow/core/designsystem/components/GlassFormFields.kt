package com.anish18.classflow.core.designsystem.components

import androidx.compose.animation.AnimatedVisibility
import androidx.core.graphics.toColorInt
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.material.icons.filled.UnfoldMore
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anish18.classflow.core.designsystem.glass.agsl.LiquidGlass
import com.anish18.classflow.core.designsystem.glass.agsl.LiquidGlassBackdrop
import com.anish18.classflow.core.designsystem.glass.agsl.depth.LiquidDepthShadow
import com.anish18.classflow.core.designsystem.glass.agsl.drawLiquidGlass
import com.anish18.classflow.core.designsystem.glass.agsl.effects.applyFloatingChromeGlass
import com.anish18.classflow.core.designsystem.glass.agsl.effects.applyRegularGlass
import com.anish18.classflow.core.designsystem.glass.agsl.effects.floatingChromeDepthShadow
import com.anish18.classflow.core.designsystem.glass.agsl.effects.glassFallbackSpecular
import com.anish18.classflow.core.designsystem.glass.agsl.effects.glassFallbackSurfaceColor
import com.anish18.classflow.core.designsystem.glass.agsl.shapes.LiquidCapsule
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
        Color(hex.toColorInt())
    } catch (_: Exception) {
        fallback
    }
}

/**
 * Shared native glass grouped sheet canvas color matching `UIColor.systemGroupedBackground` in a modal sheet.
 */
@Composable
fun glassSheetBackground(): Color {
    return if (ThemeState.isDark) Color(0xFF1C1C1E) else Color(0xFFF2F2F7)
}

/**
 * Shared native glass grouped card color matching `UIColor.secondarySystemGroupedBackground`.
 */
@Composable
fun liquidIosGroupedCardColor(): Color {
    return if (ThemeState.isDark) Color(0xFF2C2C2E) else Color.White
}

/**
 * Subtle hairline stroke matching iOS inset grouped cards in Light and Dark modes.
 */
@Composable
fun liquidIosGroupedCardBorderColor(): Color {
    return if (ThemeState.isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.06f)
}

/**
 * Shared glass frosted Liquid Glass toolbar action circle/capsule used in [LiquidSheetTopBar] and modal sheets.
 */
@Composable
fun LiquidSheetActionPill(
    backdrop: LiquidGlassBackdrop,
    onClick: () -> Unit,
    enabled: Boolean = true,
    accentTint: Color = Color.Unspecified,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val density = LocalDensity.current
    val isDark = ThemeState.isDark
    val isLightTheme = !isDark
    val supportsShader = LiquidGlass.supportsRefraction
    val buttonMotion = rememberLiquidGlassButtonMotion(
        pressLift = 4.dp,
        maxTravel = 12.dp,
        dragResponse = 0.28f,
        stretchAmount = 0.085f,
        glowIntensity = 0.22f,
    )
    val useTinted = accentTint.isSpecified && enabled

    Box(
        modifier = modifier
            .drawLiquidGlass(
                backdrop = backdrop,
                shape = { LiquidCapsule() },
                specular = if (supportsShader) null else {
                    { glassFallbackSpecular(isLightTheme) }
                },
                layerBlock = {
                    with(buttonMotion) { applyTransform() }
                },
                effects = {
                    if (useTinted) {
                        applyRegularGlass(
                            density = density,
                            isLightTheme = isLightTheme,
                            tint = accentTint,
                            tintAmount = 0.86f,
                            frostDp = 3.dp,
                            refractionHeightDp = 12.dp,
                            refractionAmountDp = 22.dp,
                            lightIntensity = 0.72f
                        )
                    } else {
                        applyFloatingChromeGlass(
                            density = density,
                            isLightTheme = isLightTheme,
                            lightIntensity = 0.68f
                        )
                    }
                },
                depthShadow = {
                    if (useTinted) {
                        LiquidDepthShadow(
                            radius = 12.dp,
                            offset = DpOffset(0.dp, 4.dp),
                            color = accentTint.copy(alpha = if (isDark) 0.35f else 0.25f)
                        )
                    } else {
                        floatingChromeDepthShadow(isLightTheme)
                    }
                },
                onDrawSurface = if (supportsShader) null else {
                    {
                        drawRect(
                            if (useTinted) accentTint
                            else glassFallbackSurfaceColor(isLightTheme)
                        )
                    }
                }
            )
            .clip(CircleShape)
            .liquidGlassButtonHighlight(buttonMotion) { CircleShape }
            .liquidGlassButtonInput(
                motion = buttonMotion,
                enabled = enabled,
                consumesDrag = true,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

/**
 * ClassFlow 27 Modal Form Sheet Header:
 * Left circular Liquid Glass `✕` button, centered bold title, right circular/pill `✓` button.
 */
@Composable
fun LiquidSheetTopBar(
    title: String,
    onCancel: () -> Unit,
    onConfirm: () -> Unit,
    canConfirm: Boolean,
    modifier: Modifier = Modifier,
    confirmText: String? = null
) {
    val fallbackBackdrop = LocalBackdrop.current
    val glassBackdrop = LocalLiquidGlassBackdrop.current
        ?: remember(fallbackBackdrop) { fallbackBackdrop.toLiquidGlassBackdrop() }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(top = 2.dp, bottom = 10.dp)
    ) {
        // Left: Circular Liquid Glass Dismiss (`✕`)
        LiquidSheetActionPill(
            backdrop = glassBackdrop,
            onClick = onCancel,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .size(38.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = "Cancel",
                tint = TextPrimary,
                modifier = Modifier.size(18.dp)
            )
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

        // Right: Circular Liquid Glass Checkmark (`✓`) or pill confirm label
        if (confirmText == null) {
            LiquidSheetActionPill(
                backdrop = glassBackdrop,
                onClick = onConfirm,
                enabled = canConfirm,
                accentTint = WaterBlue,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .size(38.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = "Save",
                    tint = if (canConfirm) Color.White else TextSecondary.copy(alpha = 0.35f),
                    modifier = Modifier.size(18.dp)
                )
            }
        } else {
            LiquidSheetActionPill(
                backdrop = glassBackdrop,
                onClick = onConfirm,
                enabled = canConfirm,
                accentTint = WaterBlue,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .height(36.dp)
            ) {
                Text(
                    text = confirmText,
                    color = if (canConfirm) Color.White else TextSecondary.copy(alpha = 0.42f),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = InterFontFamily,
                    modifier = Modifier.padding(horizontal = 14.dp)
                )
            }
        }
    }
}

/**
 * ClassFlow Inset Grouped Form Section container with uppercase header label.
 */
@Composable
fun LiquidFormSection(
    header: String? = null,
    modifier: Modifier = Modifier,
    uppercase: Boolean = false,
    containerColor: Color? = null,
    cornerRadius: Dp = 22.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val cardFill = containerColor ?: liquidIosGroupedCardColor()
    val cardBorder = liquidIosGroupedCardBorderColor()
    val cardShape = RoundedCornerShape(cornerRadius)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        if (!header.isNullOrBlank()) {
            Text(
                text = if (uppercase) header.uppercase() else header,
                color = TextSecondary.copy(alpha = 0.85f),
                fontSize = if (uppercase) 11.5.sp else 14.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = if (uppercase) 0.55.sp else (-0.1).sp,
                fontFamily = InterFontFamily,
                modifier = Modifier.padding(start = 16.dp)
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .background(cardFill)
                .border(0.55.dp, cardBorder, cardShape),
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
                    .size(40.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClickLabel = "Clear field"
                    ) { onValueChange("") },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(if (isDark) Color.White.copy(alpha = 0.16f) else Color.Black.copy(alpha = 0.12f)),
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
}

/**
 * Soft glass pill container fill color matching Settings / Form right choose buttons.
 */
@Composable
fun liquidFormPickerSurfaceColor(accentColor: Color): Color {
    val isDark = ThemeState.isDark
    val isNeutral = accentColor == TextSecondary || !accentColor.isSpecified
    return if (isNeutral) {
        if (isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.06f)
    } else {
        accentColor.copy(alpha = 0.14f)
    }
}

/**
 * Hairline border color paired with [liquidFormPickerSurfaceColor] for pill choose buttons.
 */
@Composable
fun liquidFormPickerBorderColor(accentColor: Color): Color {
    val isDark = ThemeState.isDark
    val isNeutral = accentColor == TextSecondary || !accentColor.isSpecified
    return if (isNeutral) {
        if (isDark) Color.White.copy(alpha = 0.16f) else Color.Black.copy(alpha = 0.10f)
    } else {
        accentColor.copy(alpha = 0.28f)
    }
}

/**
 * Inner content of a right-side iOS form picker choose pill, reused directly as
 * [LiquidGlassMenu]'s `anchorContent` so the pill morphs seamlessly into the menu surface.
 */
@Composable
fun LiquidFormPickerPillContent(
    valueText: String,
    accentColor: Color = TextSecondary,
    leadingDotColor: Color? = null,
    inlineStyle: Boolean = false,
    modifier: Modifier = Modifier
) {
    val contentTint = when {
        inlineStyle -> TextSecondary
        accentColor == TextSecondary || !accentColor.isSpecified -> TextPrimary
        else -> accentColor
    }
    Row(
        modifier = modifier.padding(
            horizontal = if (inlineStyle) 2.dp else 11.dp,
            vertical = if (inlineStyle) 4.dp else 5.dp
        ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (inlineStyle) 4.dp else 5.dp)
    ) {
        if (leadingDotColor != null && !inlineStyle) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(leadingDotColor)
            )
        }
        Text(
            text = valueText,
            color = contentTint,
            fontSize = if (inlineStyle) 15.sp else 14.sp,
            fontWeight = if (inlineStyle) FontWeight.Normal else FontWeight.SemiBold,
            fontFamily = InterFontFamily,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
        Icon(
            imageVector = Icons.Default.UnfoldMore,
            contentDescription = null,
            tint = contentTint.copy(alpha = 0.85f),
            modifier = Modifier.size(14.dp)
        )
    }
}

/**
 * Interactive iOS Picker Row (`Title` left, right-side Liquid Glass or inline choose button).
 */
@Composable
fun LiquidFormPickerRow(
    title: String,
    valueText: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingDotColor: Color? = null,
    accentColor: Color = TextSecondary,
    inlineStyle: Boolean = false,
    stackWhenLong: Boolean = false,
    pickerHidden: Boolean = false,
    onPickerBoundsChanged: ((Rect) -> Unit)? = null,
    dropdownExpanded: Boolean = false,
    onDismissDropdown: () -> Unit = {},
    dropdownContent: @Composable ColumnScope.() -> Unit = {}
) {
    val isDark = ThemeState.isDark
    val menuContainerColor = if (isDark) Color(0xFF242428) else Color(0xFFFDFDFF)
    var pillCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val pillBg = if (inlineStyle) Color.Transparent else liquidFormPickerSurfaceColor(accentColor)
    val pillBorder = if (inlineStyle) Color.Transparent else liquidFormPickerBorderColor(accentColor)
    val triggerClick: () -> Unit = {
        pillCoords?.takeIf { it.isAttached }?.let { coords ->
            onPickerBoundsChanged?.invoke(coords.boundsInWindow())
        }
        onClick()
    }
    val stacked = stackWhenLong && valueText.length > 20

    val pillMotion = rememberLiquidGlassButtonMotion(
        pressLift = 3.dp,
        maxTravel = 9.dp,
        dragResponse = 0.24f,
        stretchAmount = 0.065f,
        glowIntensity = 0.18f,
    )
    val pickerAnchor = @Composable { anchorMod: Modifier ->
        Box(
            modifier = anchorMod
                .onGloballyPositioned { coords ->
                    pillCoords = coords
                    if (coords.isAttached) {
                        onPickerBoundsChanged?.invoke(coords.boundsInWindow())
                    }
                }
                .graphicsLayer {
                    with(pillMotion) { applyTransform() }
                    alpha = if (pickerHidden) 0f else 1f
                }
                .clip(CircleShape)
                .then(
                    if (inlineStyle) Modifier
                    else Modifier
                        .background(pillBg)
                        .border(0.75.dp, pillBorder, CircleShape)
                )
                .liquidGlassButtonHighlight(pillMotion) { CircleShape }
                .liquidGlassButtonInput(
                    motion = pillMotion,
                    enabled = !pickerHidden,
                    consumesDrag = false,
                    contentDescription = valueText,
                    onClick = triggerClick
                )
        ) {
            LiquidFormPickerPillContent(
                valueText = valueText,
                accentColor = accentColor,
                leadingDotColor = leadingDotColor,
                inlineStyle = inlineStyle
            )
        }
    }

    if (stacked) {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .clickable(onClick = triggerClick)
                .padding(horizontal = 16.dp, vertical = 11.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = title,
                color = TextPrimary,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.Normal,
                fontFamily = InterFontFamily,
                maxLines = 1
            )
            Box(
                modifier = Modifier.fillMaxWidth().padding(start = 12.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                pickerAnchor(Modifier)
            }
        }
    } else {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clickable(onClick = triggerClick)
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
                maxLines = 1,
                modifier = Modifier.padding(end = 12.dp)
            )

            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterEnd
            ) {
                pickerAnchor(Modifier)

                if (dropdownExpanded) {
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
                    .clip(CircleShape)
                    .background(pillBg)
                    .padding(horizontal = 12.dp, vertical = 6.dp)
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
            onCheckedChange = onCheckedChange,
            backdrop = LocalBackdrop.current
        )
    }
}

@Composable
fun LiquidFormAlertRow(
    message: String,
    modifier: Modifier = Modifier,
    isError: Boolean = false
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
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector = Icons.Outlined.Delete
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
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IosCourseColors.forEach { swatch ->
            val color = parseCourseColorSafe(swatch.hex)
            val isSelected = selectedHex.equals(swatch.hex, ignoreCase = true)
            Box(
                modifier = Modifier
                    .size(swatchSize + 6.dp)
                    .then(
                        if (isSelected) {
                            Modifier.border(width = 2.dp, color = TextPrimary, shape = CircleShape)
                        } else {
                            Modifier
                        }
                    )
                    .clip(CircleShape)
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelectHex(swatch.hex)
                    },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(swatchSize)
                        .shadow(
                            elevation = if (isSelected) 4.dp else 1.5.dp,
                            shape = CircleShape,
                            spotColor = color.copy(alpha = 0.45f)
                        )
                        .clip(CircleShape)
                        .background(color)
                )
            }
        }
    }
}
