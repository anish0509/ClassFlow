package com.anish18.classflow.core.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anish18.classflow.core.designsystem.theme.InterFontFamily
import com.anish18.classflow.core.designsystem.theme.ThemeState
import com.anish18.classflow.core.designsystem.glass.backdrop.Backdrop
import com.anish18.classflow.core.designsystem.glass.agsl.LiquidGlassBackdrop
import com.anish18.classflow.core.designsystem.glass.agsl.components.LiquidGlassMenu
import com.anish18.classflow.core.designsystem.glass.agsl.components.LiquidGlassMenuDivider
import com.anish18.classflow.core.designsystem.glass.agsl.components.LiquidGlassMenuHairline
import com.anish18.classflow.core.designsystem.glass.agsl.components.LiquidGlassMenuItem
import com.anish18.classflow.core.designsystem.glass.agsl.components.liquidMenuItemReveal

import com.anish18.classflow.core.designsystem.glass.agsl.sources.emptyLiquidGlassSource

data class LiquidActionItem<T>(
    val value: T,
    val label: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    val glyph: com.anish18.classflow.core.designsystem.components.Glyph? = null,
    val isDestructive: Boolean = false,
    val enabled: Boolean = true
)

/**
 * Authentic Apple iOS Liquid Glass Context Menu powered by [LiquidGlassMenu].
 *
 * Morphs seamlessly out of a droplet seed at [anchorBounds] using liquid glass physics,
 * luminous specular highlight rim, optical refraction, and hairline dividers.
 */
@Composable
fun <T> LiquidContextMenu(
    visible: Boolean,
    onDismissRequest: () -> Unit,
    items: List<Pair<T, String>>,
    selectedItem: T,
    onItemSelected: (T) -> Unit,
    anchorBounds: Rect?,
    modifier: Modifier = Modifier,
    backdrop: Backdrop = LocalBackdrop.current,
    liquidBackdrop: LiquidGlassBackdrop = remember(backdrop) { backdrop.toLiquidGlassBackdrop() },
    accentColor: Color? = null,
    width: Dp = 190.dp,
    leadingIcons: Map<T, androidx.compose.ui.graphics.vector.ImageVector> = emptyMap(),
    @Suppress("UNUSED_PARAMETER") alignment: Alignment.Horizontal = Alignment.End,
    @Suppress("UNUSED_PARAMETER") containerColor: Color? = null,
    @Suppress("UNUSED_PARAMETER") originLabel: String? = null,
    @Suppress("UNUSED_PARAMETER") originContent: (@Composable () -> Unit)? = null,
    onDismissFinished: (() -> Unit)? = null
) {
    val density = LocalDensity.current
    val effectiveLiquidGlassBackdrop = liquidBackdrop
    val resolvedAnchor = anchorBounds?.takeIf { it != Rect.Zero }

    if (resolvedAnchor == null && !visible) return

    val effectiveAnchor = resolvedAnchor ?: run {
        val screenW = density.run { LocalConfiguration.current.screenWidthDp.dp.toPx() }
        val screenH = density.run { LocalConfiguration.current.screenHeightDp.dp.toPx() }
        Rect(screenW / 2f - 20f, screenH / 3f, screenW / 2f + 20f, screenH / 3f + 40f)
    }

    val resolvedSelectedColor = accentColor ?: Color(0xFF0A84FF)
    val itemTextStyle = remember { TextStyle(fontSize = 15.5.sp, fontFamily = InterFontFamily, fontWeight = FontWeight.Normal) }

    LiquidGlassMenu(
        expanded = visible,
        onDismissRequest = onDismissRequest,
        onCollapseFinished = onDismissFinished,
        anchorBounds = effectiveAnchor,
        backdrop = effectiveLiquidGlassBackdrop,
        width = width,
        modifier = modifier
    ) {
        items.forEachIndexed { index, (value, label) ->
            val rowIcon = leadingIcons[value]
            LiquidGlassMenuItem(
                text = label,
                selected = (value == selectedItem),
                selectedColor = resolvedSelectedColor,
                textStyle = itemTextStyle,
                modifier = Modifier.liquidMenuItemReveal(index),
                leadingIcon = if (rowIcon != null) {
                    {
                        Icon(
                            imageVector = rowIcon,
                            contentDescription = null,
                            tint = resolvedSelectedColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                } else null,
                onClick = {
                    onItemSelected(value)
                    onDismissRequest()
                }
            )
        }
    }
}

/**
 * Authentic Apple iOS Liquid Glass Action Context Menu powered by [LiquidGlassMenu].
 *
 * Designed for action buttons (e.g. course options, edit/delete overflow menus).
 * Morphs seamlessly out of a droplet seed at [anchorBounds] with icons and destructive highlights.
 */
@Composable
fun <T> LiquidActionContextMenu(
    visible: Boolean,
    onDismissRequest: () -> Unit,
    items: List<LiquidActionItem<T>>,
    onItemSelected: (T) -> Unit,
    anchorBounds: Rect?,
    modifier: Modifier = Modifier,
    backdrop: Backdrop = LocalBackdrop.current,
    liquidBackdrop: LiquidGlassBackdrop = remember(backdrop) { backdrop.toLiquidGlassBackdrop() },
    width: Dp = 220.dp,
    @Suppress("UNUSED_PARAMETER") alignment: Alignment.Horizontal = Alignment.End,
    @Suppress("UNUSED_PARAMETER") containerColor: Color? = null,
    @Suppress("UNUSED_PARAMETER") originIcon: androidx.compose.ui.graphics.vector.ImageVector = Icons.Default.MoreHoriz,
    @Suppress("UNUSED_PARAMETER") glyph: com.anish18.classflow.core.designsystem.components.Glyph? = null,
    @Suppress("UNUSED_PARAMETER") originContent: (@Composable () -> Unit)? = null,
    onDismissFinished: (() -> Unit)? = null
) {
    val density = LocalDensity.current
    val effectiveLiquidGlassBackdrop = liquidBackdrop
    val resolvedAnchor = anchorBounds?.takeIf { it != Rect.Zero }

    if (resolvedAnchor == null && !visible) return

    val effectiveAnchor = resolvedAnchor ?: run {
        val screenW = density.run { LocalConfiguration.current.screenWidthDp.dp.toPx() }
        val screenH = density.run { LocalConfiguration.current.screenHeightDp.dp.toPx() }
        Rect(screenW - 60.dp.value * density.density, 80.dp.value * density.density, screenW - 16.dp.value * density.density, 120.dp.value * density.density)
    }

    val itemTextStyle = remember { TextStyle(fontSize = 15.5.sp, fontFamily = InterFontFamily, fontWeight = FontWeight.Normal) }

    LiquidGlassMenu(
        expanded = visible,
        onDismissRequest = onDismissRequest,
        onCollapseFinished = onDismissFinished,
        anchorBounds = effectiveAnchor,
        backdrop = effectiveLiquidGlassBackdrop,
        width = width,
        modifier = modifier
    ) {
        var revealIdx = 0
        items.forEachIndexed { index, item ->
            if (index > 0 && item.isDestructive && !items[index - 1].isDestructive) {
                LiquidGlassMenuDivider(modifier = Modifier.liquidMenuItemReveal(revealIdx++))
            }
            val isDestructive = item.isDestructive
            val textColor = if (isDestructive) Color(0xFFFF453A) else Color.Unspecified

            LiquidGlassMenuItem(
                text = item.label,
                enabled = item.enabled,
                textColor = textColor,
                textStyle = itemTextStyle,
                modifier = Modifier.liquidMenuItemReveal(revealIdx++),
                onClick = {
                    onItemSelected(item.value)
                    onDismissRequest()
                },
                leadingIcon = if (item.icon != null || item.glyph != null) {
                    {
                        val iconColor = if (isDestructive) Color(0xFFFF453A)
                        else if (ThemeState.isDark) Color.White.copy(alpha = 0.90f)
                        else Color(0xFF1C1C1E).copy(alpha = 0.90f)

                        if (item.icon != null) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = null,
                                tint = iconColor,
                                modifier = Modifier.size(19.dp)
                            )
                        } else if (item.glyph != null) {
                            Icon(
                                imageVector = when (item.glyph) {
                                    com.anish18.classflow.core.designsystem.components.Glyph.Plus -> Icons.Default.Add
                                    com.anish18.classflow.core.designsystem.components.Glyph.Square -> Icons.Default.Edit
                                    com.anish18.classflow.core.designsystem.components.Glyph.Circle -> Icons.Default.Person
                                    com.anish18.classflow.core.designsystem.components.Glyph.Hexagon -> Icons.Default.Delete
                                    else -> Icons.Default.MoreHoriz
                                },
                                contentDescription = null,
                                tint = iconColor,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                } else null
            )
        }
    }
}

/**
 * Authentic Apple iOS Liquid Glass Dropdown Menu for form controls and selectors.
 * Morphs seamlessly out of the right-side choose pill at [anchorBounds] using [LiquidGlassMenu],
 * with optional hairline dividers, leading icons/dots, and selection checkmark.
 */
@Composable
fun <T> IosLiquidDropdownMenu(
    visible: Boolean,
    onDismissRequest: () -> Unit,
    items: List<Pair<T, String>>,
    selectedItem: T,
    onItemSelected: (T) -> Unit,
    anchorBounds: Rect?,
    modifier: Modifier = Modifier,
    backdrop: Backdrop = LocalBackdrop.current,
    liquidBackdrop: LiquidGlassBackdrop = remember(backdrop) { backdrop.toLiquidGlassBackdrop() },
    accentColor: Color = Color(0xFF0091FF),
    width: Dp = 196.dp,
    cornerRadius: Dp = 30.dp,
    showHairlines: Boolean = true,
    leadingIcons: Map<T, ImageVector> = emptyMap(),
    leadingDots: Map<T, Color> = emptyMap(),
    dividerAfterIndices: Set<Int> = emptySet(),
    anchorSurfaceColor: Color = Color.Unspecified,
    anchorBorderColor: Color = Color.Unspecified,
    anchorContent: (@Composable (morph: Float) -> Unit)? = null,
    onOriginVisibilityChanged: ((hidden: Boolean) -> Unit)? = null,
    onDismissFinished: (() -> Unit)? = null
) {
    val density = LocalDensity.current
    val effectiveLiquidGlassBackdrop = liquidBackdrop
    val resolvedAnchor = anchorBounds?.takeIf { it != Rect.Zero }

    if (resolvedAnchor == null && !visible) return

    val effectiveAnchor = resolvedAnchor ?: run {
        val screenW = density.run { LocalConfiguration.current.screenWidthDp.dp.toPx() }
        val screenH = density.run { LocalConfiguration.current.screenHeightDp.dp.toPx() }
        Rect(screenW / 2f - 20f, screenH / 3f, screenW / 2f + 20f, screenH / 3f + 40f)
    }

    val itemTextStyle = remember { TextStyle(fontSize = 15.5.sp, fontFamily = InterFontFamily, fontWeight = FontWeight.Normal) }

    LiquidGlassMenu(
        expanded = visible,
        onDismissRequest = onDismissRequest,
        onCollapseFinished = onDismissFinished,
        anchorBounds = effectiveAnchor,
        backdrop = effectiveLiquidGlassBackdrop,
        width = width,
        cornerRadius = cornerRadius,
        anchorSurfaceColor = anchorSurfaceColor,
        anchorBorderColor = anchorBorderColor,
        anchorContent = anchorContent,
        onOriginVisibilityChanged = onOriginVisibilityChanged,
        modifier = modifier
    ) {
        var revealIdx = 0
        items.forEachIndexed { index, (value, label) ->
            if (index > 0) {
                if ((index - 1) in dividerAfterIndices) {
                    LiquidGlassMenuDivider(modifier = Modifier.liquidMenuItemReveal(revealIdx++))
                } else if (showHairlines) {
                    LiquidGlassMenuHairline(modifier = Modifier.liquidMenuItemReveal(revealIdx++))
                }
            }
            val rowIcon = leadingIcons[value]
            val rowDot = leadingDots[value]
            LiquidGlassMenuItem(
                text = label,
                selected = (value == selectedItem),
                selectedColor = accentColor,
                textStyle = itemTextStyle,
                modifier = Modifier.liquidMenuItemReveal(revealIdx++),
                leadingIcon = when {
                    rowIcon != null -> {
                        {
                            Icon(
                                imageVector = rowIcon,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    rowDot != null -> {
                        {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(rowDot)
                            )
                        }
                    }
                    else -> null
                },
                onClick = {
                    onItemSelected(value)
                    onDismissRequest()
                }
            )
        }
    }
}

/**
 * Menu Emergence Button compatibility layer delegating to [LiquidActionContextMenu].
 */
@Composable
fun <T> LiquidEmergentMenuButton(
    isOpen: Boolean,
    onToggleOpen: () -> Unit,
    items: List<LiquidActionItem<T>>,
    onItemSelected: (T) -> Unit,
    modifier: Modifier = Modifier,
    onDismiss: () -> Unit = onToggleOpen,
    @Suppress("UNUSED_PARAMETER") buttonSize: Dp = 52.dp,
    panelWidth: Dp = 220.dp,
    @Suppress("UNUSED_PARAMETER") panelGap: Dp = 16.dp,
    backdrop: Backdrop = LocalBackdrop.current,
    liquidBackdrop: LiquidGlassBackdrop = LocalLiquidGlassBackdrop.current ?: remember(backdrop) { backdrop.toLiquidGlassBackdrop() },
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    glyph: com.anish18.classflow.core.designsystem.components.Glyph = com.anish18.classflow.core.designsystem.components.Glyph.DotsThree
) {
    LiquidActionContextMenu(
        visible = isOpen,
        onDismissRequest = onDismiss,
        items = items,
        onItemSelected = onItemSelected,
        anchorBounds = null,
        modifier = modifier,
        backdrop = backdrop,
        liquidBackdrop = liquidBackdrop,
        width = panelWidth,
        originIcon = icon ?: Icons.Default.MoreHoriz,
        glyph = glyph
    )
}
