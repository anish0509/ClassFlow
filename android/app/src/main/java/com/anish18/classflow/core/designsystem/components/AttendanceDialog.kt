package com.anish18.classflow.core.designsystem.components

import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DoNotDisturbOn
import androidx.compose.material.icons.filled.EventRepeat
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anish18.classflow.core.data.model.AttendanceStatus
import com.anish18.classflow.core.data.model.CourseAttachment
import com.anish18.classflow.core.designsystem.theme.InterFontFamily
import com.anish18.classflow.core.designsystem.theme.TextPrimary
import com.anish18.classflow.core.designsystem.theme.TextSecondary
import com.anish18.classflow.core.designsystem.theme.ThemeState
import com.anish18.classflow.core.designsystem.glass.backdrop.Backdrop
import com.anish18.classflow.core.designsystem.glass.agsl.LiquidGlassBackdrop
import com.anish18.classflow.core.designsystem.glass.agsl.components.LiquidGlassMenu
import com.anish18.classflow.core.designsystem.glass.agsl.components.LiquidGlassMenuDivider
import com.anish18.classflow.core.designsystem.glass.agsl.components.LiquidGlassMenuItem
import com.anish18.classflow.core.designsystem.glass.agsl.components.liquidMenuItemReveal
import com.anish18.classflow.core.designsystem.glass.agsl.sources.emptyLiquidGlassSource
import dev.chrisbanes.haze.HazeState

/**
 * Authentic Apple iOS Liquid Glass Context Menu for Marking Attendance,
 * powered by [LiquidGlassMenu]. Morphs out of a droplet seed at [anchorBounds].
 */
@Composable
fun AttendanceDialog(
    currentStatus: String?,
    @Suppress("UNUSED_PARAMETER") isFuture: Boolean,
    visible: Boolean,
    onDismissRequest: () -> Unit,
    onMarkAttendance: (status: String) -> Unit,
    onClearAttendance: () -> Unit,
    onShiftClick: () -> Unit,
    anchorBounds: Rect? = null,
    @Suppress("UNUSED_PARAMETER") badgeText: String? = null,
    @Suppress("UNUSED_PARAMETER") badgeColor: Color = Color.Unspecified,
    @Suppress("UNUSED_PARAMETER") badgeBgColor: Color? = null,
    @Suppress("UNUSED_PARAMETER") hazeState: HazeState? = null,
    isExtraClass: Boolean = false,
    onDeleteExtraClass: (() -> Unit)? = null,
    isShiftedIn: Boolean = false,
    onRestoreShift: (() -> Unit)? = null,
    courseName: String? = null,
    @Suppress("UNUSED_PARAMETER") courseColorHex: String? = null,
    sessionTime: String? = null,
    @Suppress("UNUSED_PARAMETER") sessionRoom: String? = null,
    @Suppress("UNUSED_PARAMETER") attachments: List<CourseAttachment> = emptyList(),
    @Suppress("UNUSED_PARAMETER") onAddAttachment: ((Uri) -> Unit)? = null,
    @Suppress("UNUSED_PARAMETER") onDeleteAttachment: ((CourseAttachment) -> Unit)? = null,
    onCourseDetailsClick: (() -> Unit)? = null,
    onOriginVisibilityChanged: ((Boolean) -> Unit)? = null,
    onDismissFinished: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    backdrop: Backdrop = LocalBackdrop.current
) {
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val isDark = ThemeState.isDark
    val liquidBackdrop = remember(backdrop) { backdrop.toLiquidGlassBackdrop() }

    val resolvedAnchor = anchorBounds?.takeIf { it != Rect.Zero }
    if (resolvedAnchor == null && !visible) return

    val effectiveAnchor = resolvedAnchor ?: run {
        val screenW = density.run { LocalConfiguration.current.screenWidthDp.dp.toPx() }
        val screenH = density.run { LocalConfiguration.current.screenHeightDp.dp.toPx() }
        Rect(screenW / 2f - 20f, screenH / 2f - 20f, screenW / 2f + 20f, screenH / 2f + 20f)
    }

    val isPresent = AttendanceStatus.isAttended(currentStatus)
    val isAbsent = AttendanceStatus.isAbsent(currentStatus)
    val isCancelled = AttendanceStatus.isCancelled(currentStatus)
    val isShifted = AttendanceStatus.isShifted(currentStatus)

    val pillStyle = resolveAttendancePillStyle(
        attendanceStatus = currentStatus,
        isShifted = isShifted || isShiftedIn
    )
    val itemTextStyle = remember { TextStyle(fontSize = 15.5.sp, fontFamily = InterFontFamily, fontWeight = FontWeight.Normal) }

    LiquidGlassMenu(
        expanded = visible,
        onDismissRequest = onDismissRequest,
        anchorBounds = effectiveAnchor,
        backdrop = liquidBackdrop,
        width = 216.dp,
        cornerRadius = 28.dp,
        anchorSurfaceColor = pillStyle.tint.copy(alpha = if (pillStyle.isEmphasized) 0.16f else 0.12f),
        anchorBorderColor = pillStyle.tint.copy(alpha = 0.32f),
        anchorContent = {
            TimelineActionPillContent(
                text = pillStyle.label,
                icon = pillStyle.icon,
                tint = pillStyle.tint,
                isEmphasized = pillStyle.isEmphasized,
                showChevron = true
            )
        },
        onOriginVisibilityChanged = onOriginVisibilityChanged,
        onCollapseFinished = onDismissFinished,
        modifier = modifier
    ) {
        val headerLabel = buildString {
            if (!courseName.isNullOrBlank()) append(courseName)
            if (!sessionTime.isNullOrBlank()) {
                if (isNotEmpty()) append(" • ")
                append(sessionTime)
            }
        }
        var rowIndex = 0
        if (headerLabel.isNotBlank()) {
            Text(
                text = headerLabel,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                fontFamily = InterFontFamily,
                color = if (isDark) Color.White.copy(alpha = 0.55f) else Color(0xFF1C1C1E).copy(alpha = 0.58f),
                maxLines = 2,
                modifier = Modifier
                    .liquidMenuItemReveal(rowIndex++)
                    .padding(start = 48.dp, end = 18.dp, top = 8.dp, bottom = 8.dp)
            )
        }

        val iosMenuBlue = if (isDark) Color(0xFF0A84FF) else Color(0xFF007AFF)

        // Present
        LiquidGlassMenuItem(
            text = "Present",
            selected = isPresent,
            selectedColor = iosMenuBlue,
            textStyle = itemTextStyle,
            modifier = Modifier.liquidMenuItemReveal(rowIndex++),
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = iosMenuBlue,
                    modifier = Modifier.size(18.dp)
                )
            },
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                if (isPresent) onClearAttendance()
                else onMarkAttendance(AttendanceStatus.PRESENT.value)
                onDismissRequest()
            }
        )

        // Absent
        LiquidGlassMenuItem(
            text = "Absent",
            selected = isAbsent,
            selectedColor = iosMenuBlue,
            textStyle = itemTextStyle,
            modifier = Modifier.liquidMenuItemReveal(rowIndex++),
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.Cancel,
                    contentDescription = null,
                    tint = iosMenuBlue,
                    modifier = Modifier.size(18.dp)
                )
            },
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                if (isAbsent) onClearAttendance()
                else onMarkAttendance(AttendanceStatus.ABSENT.value)
                onDismissRequest()
            }
        )

        // Shift (iOS puts Shift 3rd, right above Cancel)
        LiquidGlassMenuItem(
            text = "Shift",
            selected = isShifted || isShiftedIn,
            selectedColor = iosMenuBlue,
            textStyle = itemTextStyle,
            modifier = Modifier.liquidMenuItemReveal(rowIndex++),
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.EventRepeat,
                    contentDescription = null,
                    tint = iosMenuBlue,
                    modifier = Modifier.size(18.dp)
                )
            },
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onShiftClick()
                onDismissRequest()
            }
        )

        // Cancel (iOS puts Cancel 4th with slash circle icon)
        LiquidGlassMenuItem(
            text = "Cancel",
            selected = isCancelled,
            selectedColor = iosMenuBlue,
            textStyle = itemTextStyle,
            modifier = Modifier.liquidMenuItemReveal(rowIndex++),
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.DoNotDisturbOn,
                    contentDescription = null,
                    tint = iosMenuBlue,
                    modifier = Modifier.size(18.dp)
                )
            },
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                if (isCancelled) onClearAttendance()
                else onMarkAttendance(AttendanceStatus.CANCELLED.value)
                onDismissRequest()
            }
        )

        val hasFooterSection = ((isShiftedIn || isShifted) && onRestoreShift != null) ||
            currentStatus != null ||
            (isExtraClass && onDeleteExtraClass != null) ||
            onCourseDetailsClick != null

        if (hasFooterSection) {
            LiquidGlassMenuDivider(modifier = Modifier.liquidMenuItemReveal(rowIndex))
        }

        if ((isShiftedIn || isShifted) && onRestoreShift != null) {
            LiquidGlassMenuItem(
                text = "Restore Original Slot",
                textColor = iosMenuBlue,
                textStyle = itemTextStyle,
                modifier = Modifier.liquidMenuItemReveal(rowIndex++),
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Replay,
                        contentDescription = null,
                        tint = iosMenuBlue,
                        modifier = Modifier.size(17.dp)
                    )
                },
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onRestoreShift()
                    onDismissRequest()
                }
            )
        } else if (currentStatus != null) {
            LiquidGlassMenuItem(
                text = "Reset Attendance",
                textColor = Color(0xFFFF453A),
                textStyle = itemTextStyle,
                modifier = Modifier.liquidMenuItemReveal(rowIndex++),
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Replay,
                        contentDescription = null,
                        tint = Color(0xFFFF453A),
                        modifier = Modifier.size(17.dp)
                    )
                },
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClearAttendance()
                    onDismissRequest()
                }
            )
        }

        if (isExtraClass && onDeleteExtraClass != null) {
            LiquidGlassMenuItem(
                text = "Delete Extra Class",
                textColor = Color(0xFFFF453A),
                textStyle = itemTextStyle,
                modifier = Modifier.liquidMenuItemReveal(rowIndex++),
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = null,
                        tint = Color(0xFFFF453A),
                        modifier = Modifier.size(17.dp)
                    )
                },
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onDeleteExtraClass()
                    onDismissRequest()
                }
            )
        }

        if (onCourseDetailsClick != null) {
            LiquidGlassMenuItem(
                text = "Course Details",
                textStyle = itemTextStyle,
                modifier = Modifier.liquidMenuItemReveal(rowIndex),
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = null,
                        tint = iosMenuBlue,
                        modifier = Modifier.size(17.dp)
                    )
                },
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onCourseDetailsClick()
                    onDismissRequest()
                }
            )
        }
    }
}
