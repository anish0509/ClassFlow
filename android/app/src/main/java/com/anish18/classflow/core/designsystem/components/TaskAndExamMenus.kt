package com.anish18.classflow.core.designsystem.components

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anish18.classflow.core.designsystem.glass.agsl.components.LiquidGlassMenu
import com.anish18.classflow.core.designsystem.glass.agsl.components.LiquidGlassMenuDivider
import com.anish18.classflow.core.designsystem.glass.agsl.components.LiquidGlassMenuItem
import com.anish18.classflow.core.designsystem.glass.agsl.components.liquidMenuItemReveal
import com.anish18.classflow.core.designsystem.glass.engine.Backdrop
import com.anish18.classflow.core.designsystem.theme.InterFontFamily
import com.anish18.classflow.core.designsystem.theme.NeonGreen
import com.anish18.classflow.core.designsystem.theme.NeonOrange
import com.anish18.classflow.core.designsystem.theme.NeonRed
import com.anish18.classflow.core.designsystem.theme.ThemeState

/**
 * ClassFlow Task Context Menu matching ScheduleTimelineCards TaskTimelineGlassCard.
 */
@Composable
fun TaskActionDialog(
    visible: Boolean,
    isCompleted: Boolean,
    onDismissRequest: () -> Unit,
    onToggleComplete: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenCourse: (() -> Unit)? = null,
    isOverdue: Boolean = false,
    courseColorHex: String? = null,
    headerLabel: String? = null,
    showAnchorContent: Boolean = true,
    anchorBounds: Rect? = null,
    onOriginVisibilityChanged: ((Boolean) -> Unit)? = null,
    backdrop: Backdrop = LocalBackdrop.current,
    onDismissFinished: (() -> Unit)? = null
) {
    val density = LocalDensity.current
    val isDark = ThemeState.isDark
    val liquidBackdrop = remember(backdrop) { backdrop.toLiquidGlassBackdrop() }

    val resolvedAnchor = anchorBounds?.takeIf { it != Rect.Zero }
    if (resolvedAnchor == null && !visible) return

    val effectiveAnchor = resolvedAnchor ?: run {
        val screenW = density.run { LocalConfiguration.current.screenWidthDp.dp.toPx() }
        val screenH = density.run { LocalConfiguration.current.screenHeightDp.dp.toPx() }
        Rect(screenW / 2f - 20f, screenH / 2f - 20f, screenW / 2f + 20f, screenH / 2f + 20f)
    }

    val accentColor = when {
        isCompleted -> NeonGreen
        isOverdue -> NeonRed
        else -> parseHexColorSafe(courseColorHex, NeonOrange)
    }
    val pillTint = if (isCompleted) NeonGreen else accentColor
    val itemTextStyle = remember { TextStyle(fontSize = 15.5.sp, fontFamily = InterFontFamily, fontWeight = FontWeight.Normal) }

    LiquidGlassMenu(
        expanded = visible,
        onDismissRequest = onDismissRequest,
        anchorBounds = effectiveAnchor,
        backdrop = liquidBackdrop,
        width = 214.dp,
        cornerRadius = 34.dp,
        anchorSurfaceColor = pillTint.copy(alpha = if (isCompleted) 0.16f else 0.12f),
        anchorBorderColor = pillTint.copy(alpha = 0.32f),
        anchorContent = if (showAnchorContent) {
            {
                TimelineActionPillContent(
                    text = if (isCompleted) "Done" else "Mark",
                    icon = if (isCompleted) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                    tint = pillTint,
                    isEmphasized = isCompleted,
                    showChevron = true
                )
            }
        } else null,
        onOriginVisibilityChanged = onOriginVisibilityChanged,
        onCollapseFinished = onDismissFinished,
        modifier = modifier
    ) {
        var rowIndex = 0
        if (!headerLabel.isNullOrBlank()) {
            Text(
                text = headerLabel,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                fontFamily = InterFontFamily,
                color = if (isDark) Color.White.copy(alpha = 0.55f) else Color(0xFF1C1C1E).copy(alpha = 0.58f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .liquidMenuItemReveal(rowIndex++)
                    .padding(start = 48.dp, end = 18.dp, top = 10.dp, bottom = 8.dp)
            )
        }
        LiquidGlassMenuItem(
            text = if (isCompleted) "Mark Pending" else "Mark Completed",
            textStyle = itemTextStyle,
            modifier = Modifier.liquidMenuItemReveal(rowIndex++),
            onClick = {
                onToggleComplete()
                onDismissRequest()
            },
            leadingIcon = {
                Icon(
                    imageVector = if (isCompleted) Icons.Default.Replay else Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = if (isCompleted) Color(0xFFFF9F0A) else Color(0xFF30D158),
                    modifier = Modifier.size(18.dp)
                )
            }
        )

        LiquidGlassMenuItem(
            text = "Edit Task",
            textStyle = itemTextStyle,
            modifier = Modifier.liquidMenuItemReveal(rowIndex++),
            onClick = {
                onEdit()
                onDismissRequest()
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.Edit,
                    contentDescription = null,
                    tint = if (isDark) Color.White.copy(alpha = 0.90f) else Color(0xFF1C1C1E),
                    modifier = Modifier.size(18.dp)
                )
            }
        )

        if (onOpenCourse != null) {
            LiquidGlassMenuItem(
                text = "Open Course",
                textStyle = itemTextStyle,
                modifier = Modifier.liquidMenuItemReveal(rowIndex++),
                onClick = {
                    onOpenCourse()
                    onDismissRequest()
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Book,
                        contentDescription = null,
                        tint = Color(0xFF0A84FF),
                        modifier = Modifier.size(18.dp)
                    )
                }
            )
        }

        LiquidGlassMenuDivider(modifier = Modifier.liquidMenuItemReveal(rowIndex++))

        LiquidGlassMenuItem(
            text = "Delete Task",
            textColor = Color(0xFFFF453A),
            textStyle = itemTextStyle,
            modifier = Modifier.liquidMenuItemReveal(rowIndex),
            onClick = {
                onDelete()
                onDismissRequest()
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = null,
                    tint = Color(0xFFFF453A),
                    modifier = Modifier.size(18.dp)
                )
            }
        )
    }
}

/**
 * ClassFlow Exam Context Menu matching ScheduleTimelineCards ExamTimelineGlassCard.
 */
@Composable
fun ExamActionDialog(
    visible: Boolean,
    isCompleted: Boolean,
    onDismissRequest: () -> Unit,
    onToggleComplete: () -> Unit,
    onViewDetails: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    onEdit: (() -> Unit)? = null,
    onOpenCourse: (() -> Unit)? = null,
    headerLabel: String? = null,
    showAnchorContent: Boolean = true,
    anchorBounds: Rect? = null,
    onOriginVisibilityChanged: ((Boolean) -> Unit)? = null,
    backdrop: Backdrop = LocalBackdrop.current,
    onDismissFinished: (() -> Unit)? = null
) {
    val density = LocalDensity.current
    val isDark = ThemeState.isDark
    val liquidBackdrop = remember(backdrop) { backdrop.toLiquidGlassBackdrop() }

    val resolvedAnchor = anchorBounds?.takeIf { it != Rect.Zero }
    if (resolvedAnchor == null && !visible) return

    val effectiveAnchor = resolvedAnchor ?: run {
        val screenW = density.run { LocalConfiguration.current.screenWidthDp.dp.toPx() }
        val screenH = density.run { LocalConfiguration.current.screenHeightDp.dp.toPx() }
        Rect(screenW / 2f - 20f, screenH / 2f - 20f, screenW / 2f + 20f, screenH / 2f + 20f)
    }

    val pillTint = if (isCompleted) NeonGreen else Color(0xFFFF2D55)
    val itemTextStyle = remember { TextStyle(fontSize = 15.5.sp, fontFamily = InterFontFamily, fontWeight = FontWeight.Normal) }

    LiquidGlassMenu(
        expanded = visible,
        onDismissRequest = onDismissRequest,
        anchorBounds = effectiveAnchor,
        backdrop = liquidBackdrop,
        width = 214.dp,
        cornerRadius = 34.dp,
        anchorSurfaceColor = pillTint.copy(alpha = if (isCompleted) 0.16f else 0.12f),
        anchorBorderColor = pillTint.copy(alpha = 0.32f),
        anchorContent = if (showAnchorContent) {
            {
                TimelineActionPillContent(
                    text = if (isCompleted) "Done" else "Mark",
                    icon = if (isCompleted) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                    tint = pillTint,
                    isEmphasized = isCompleted,
                    showChevron = true
                )
            }
        } else null,
        onOriginVisibilityChanged = onOriginVisibilityChanged,
        onCollapseFinished = onDismissFinished,
        modifier = modifier
    ) {
        var rowIndex = 0
        if (!headerLabel.isNullOrBlank()) {
            Text(
                text = headerLabel,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                fontFamily = InterFontFamily,
                color = if (isDark) Color.White.copy(alpha = 0.55f) else Color(0xFF1C1C1E).copy(alpha = 0.58f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .liquidMenuItemReveal(rowIndex++)
                    .padding(start = 48.dp, end = 18.dp, top = 10.dp, bottom = 8.dp)
            )
        }
        LiquidGlassMenuItem(
            text = if (isCompleted) "Mark Pending" else "Mark Completed",
            textStyle = itemTextStyle,
            modifier = Modifier.liquidMenuItemReveal(rowIndex++),
            onClick = {
                onToggleComplete()
                onDismissRequest()
            },
            leadingIcon = {
                Icon(
                    imageVector = if (isCompleted) Icons.Default.Replay else Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = if (isCompleted) Color(0xFFFF9F0A) else Color(0xFF30D158),
                    modifier = Modifier.size(18.dp)
                )
            }
        )

        if (onEdit != null) {
            LiquidGlassMenuItem(
                text = "Edit Exam",
                textStyle = itemTextStyle,
                modifier = Modifier.liquidMenuItemReveal(rowIndex++),
                onClick = {
                    onEdit()
                    onDismissRequest()
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = null,
                        tint = if (isDark) Color.White.copy(alpha = 0.90f) else Color(0xFF1C1C1E),
                        modifier = Modifier.size(18.dp)
                    )
                }
            )
        } else {
            LiquidGlassMenuItem(
                text = "Exam Details",
                textStyle = itemTextStyle,
                modifier = Modifier.liquidMenuItemReveal(rowIndex++),
                onClick = {
                    onViewDetails()
                    onDismissRequest()
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = null,
                        tint = if (isDark) Color.White.copy(alpha = 0.90f) else Color(0xFF1C1C1E),
                        modifier = Modifier.size(18.dp)
                    )
                }
            )
        }

        if (onOpenCourse != null) {
            LiquidGlassMenuItem(
                text = "Open Course",
                textStyle = itemTextStyle,
                modifier = Modifier.liquidMenuItemReveal(rowIndex++),
                onClick = {
                    onOpenCourse()
                    onDismissRequest()
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Book,
                        contentDescription = null,
                        tint = Color(0xFF0A84FF),
                        modifier = Modifier.size(18.dp)
                    )
                }
            )
        }

        LiquidGlassMenuDivider(modifier = Modifier.liquidMenuItemReveal(rowIndex++))

        LiquidGlassMenuItem(
            text = "Delete Exam",
            textColor = Color(0xFFFF453A),
            textStyle = itemTextStyle,
            modifier = Modifier.liquidMenuItemReveal(rowIndex),
            onClick = {
                onDelete()
                onDismissRequest()
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = null,
                    tint = Color(0xFFFF453A),
                    modifier = Modifier.size(18.dp)
                )
            }
        )
    }
}
