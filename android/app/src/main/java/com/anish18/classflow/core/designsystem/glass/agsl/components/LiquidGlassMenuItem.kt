package com.anish18.classflow.core.designsystem.glass.agsl.components

import android.graphics.RectF
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anish18.classflow.core.designsystem.theme.ThemeState

private val MenuItemMinHeight = 48.dp
private val MenuItemHorizontalPadding = 16.dp
private val DefaultMenuItemTextStyle = TextStyle(fontSize = 16.sp)

internal class MenuRowEntry(
    val key: Any,
    val rect: RectF = RectF(),
    var selectable: Boolean = true,
    var onClick: () -> Unit = {},
)

@Stable
internal class LiquidMenuScrubRegistry {
    private val map = linkedMapOf<Any, MenuRowEntry>()

    var columnCoords: LayoutCoordinates? = null

    fun register(key: Any, rect: RectF, selectable: Boolean, onClick: () -> Unit) {
        val existing = map[key]
        if (existing != null) {
            existing.rect.set(rect)
            existing.selectable = selectable
            existing.onClick = onClick
        } else {
            map[key] = MenuRowEntry(key, RectF(rect), selectable, onClick)
        }
    }

    fun unregister(key: Any) {
        map.remove(key)
    }

    fun rowAt(x: Float, y: Float, contentWidth: Float): MenuRowEntry? {
        if (x < 0f || x > contentWidth) return null
        return map.values.firstOrNull { it.selectable && y >= it.rect.top && y < it.rect.bottom }
    }

    fun nearestRow(x: Float, y: Float, contentWidth: Float, contentHeight: Float, slack: Float): MenuRowEntry? {
        if (x < -slack || x > contentWidth + slack || y < -slack || y > contentHeight + slack) return null
        var best: MenuRowEntry? = null
        var distance = Float.MAX_VALUE
        for (row in map.values) {
            if (!row.selectable) continue
            val gap = when {
                y < row.rect.top -> row.rect.top - y
                y > row.rect.bottom -> y - row.rect.bottom
                else -> 0f
            }
            if (gap < distance) {
                distance = gap
                best = row
            }
        }
        return best
    }
}

internal val LocalLiquidMenuScrubRegistry = compositionLocalOf<LiquidMenuScrubRegistry?> { null }

/**
 * Legacy stagger modifier retained for call-site compatibility. When hosted inside the
 * optical [GlassMotion] portal, row dissolve/blur/zoom is driven as a unified optical lens.
 */
fun Modifier.liquidMenuItemReveal(@Suppress("UNUSED_PARAMETER") index: Int): Modifier = this

/**
 * Single row for [LiquidGlassMenu]. Supports normal tap, scrub-drag selection with live
 * floating highlight pill, and TalkBack accessibility actions.
 *
 * @param selected Draws the row in [selectedColor] with a trailing checkmark.
 * @param leadingIcon Optional icon drawn before [text].
 */
@Composable
fun LiquidGlassMenuItem(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    selected: Boolean = false,
    textStyle: TextStyle = DefaultMenuItemTextStyle,
    textColor: Color = Color.Unspecified,
    selectedColor: Color = Color.Unspecified,
    hapticFeedback: Boolean = true,
    leadingIcon: (@Composable () -> Unit)? = null,
) {
    val isLightTheme = !ThemeState.isDark
    val haptic = LocalHapticFeedback.current
    val scrubRegistry = LocalLiquidMenuScrubRegistry.current
    val rowKey = remember { Any() }

    val resolvedTextColor =
        if (textColor.isSpecified) textColor
        else if (isLightTheme) Color.Black else Color.White
    val resolvedSelectedColor =
        if (selectedColor.isSpecified) selectedColor
        else if (isLightTheme) Color(0xFF007AFF) else Color(0xFF0A84FF)
    val color = if (!enabled) resolvedTextColor.copy(alpha = 0.3f) else resolvedTextColor

    val wrappedClick: () -> Unit = {
        if (enabled) {
            if (hapticFeedback) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
            onClick()
        }
    }
    val latestClick by rememberUpdatedState(wrappedClick)

    if (scrubRegistry != null) {
        DisposableEffect(scrubRegistry, rowKey) {
            onDispose { scrubRegistry.unregister(rowKey) }
        }
    }

    Row(
        modifier
            .fillMaxWidth()
            .then(
                if (scrubRegistry != null) {
                    Modifier
                        .onGloballyPositioned { coords ->
                            val colCoords = scrubRegistry.columnCoords ?: return@onGloballyPositioned
                            if (!colCoords.isAttached || !coords.isAttached) return@onGloballyPositioned
                            val box = colCoords.localBoundingBoxOf(coords, clipBounds = false)
                            scrubRegistry.register(
                                key = rowKey,
                                rect = RectF(box.left, box.top, box.right, box.bottom),
                                selectable = enabled,
                                onClick = { latestClick() },
                            )
                        }
                        .semantics {
                            role = Role.Button
                            if (!enabled) disabled()
                            onClick {
                                if (enabled) {
                                    latestClick()
                                    true
                                } else {
                                    false
                                }
                            }
                        }
                } else {
                    Modifier.clickable(enabled = enabled, role = Role.Button, onClick = wrappedClick)
                },
            )
            .heightIn(min = MenuItemMinHeight)
            .padding(horizontal = MenuItemHorizontalPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leadingIcon != null) {
            leadingIcon()
            Spacer(Modifier.width(12.dp))
        }
        BasicText(
            text = text,
            style = textStyle,
            color = { color },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (selected) {
            Spacer(Modifier.width(8.dp))
            MenuCheckmark(color = resolvedSelectedColor)
        }
    }
}

/** Section separator for [LiquidGlassMenu] — recessed hairline matching iOS UIMenu section breaks. */
@Composable
fun LiquidGlassMenuDivider(
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
) {
    val isLightTheme = !ThemeState.isDark
    val resolvedColor =
        if (color.isSpecified) color
        else if (isLightTheme) Color.Black.copy(alpha = 0.10f)
        else Color.White.copy(alpha = 0.12f)
    Box(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .height(0.5.dp)
            .background(resolvedColor),
    )
}

/** Flush 0.5dp hairline separator between menu options matching iOS / Control Center menus. */
@Composable
fun LiquidGlassMenuHairline(
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
) {
    val isLightTheme = !ThemeState.isDark
    val resolvedColor =
        if (color.isSpecified) color
        else if (isLightTheme) Color.Black.copy(alpha = 0.06f)
        else Color.White.copy(alpha = 0.08f)
    Box(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .height(0.5.dp)
            .background(resolvedColor),
    )
}

@Composable
private fun MenuCheckmark(color: Color) {
    Canvas(Modifier.size(16.dp)) {
        val path = Path().apply {
            moveTo(size.width * 0.12f, size.height * 0.52f)
            lineTo(size.width * 0.4f, size.height * 0.8f)
            lineTo(size.width * 0.88f, size.height * 0.22f)
        }
        drawPath(
            path = path,
            color = color,
            style = Stroke(
                width = 2.dp.toPx(),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            ),
        )
    }
}
