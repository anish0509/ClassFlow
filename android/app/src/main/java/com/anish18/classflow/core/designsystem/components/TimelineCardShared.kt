package com.anish18.classflow.core.designsystem.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DoNotDisturbOn
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.toColorInt
import com.anish18.classflow.core.data.model.AttendanceStatus
import com.anish18.classflow.core.designsystem.glass.agsl.shapes.LiquidRoundedRectangle
import com.anish18.classflow.core.designsystem.theme.InterFontFamily
import com.anish18.classflow.core.designsystem.theme.NeonGreen
import com.anish18.classflow.core.designsystem.theme.TextPrimary
import com.anish18.classflow.core.designsystem.theme.TextSecondary
import com.anish18.classflow.core.designsystem.theme.ThemeState
import java.util.Locale

// MARK: - Shared Pure Formatters

fun parseHexColorSafe(hex: String?, fallback: Color = Color(0xFF007AFF)): Color {
    if (hex.isNullOrBlank()) return fallback
    return try {
        Color(hex.toColorInt())
    } catch (_: Exception) {
        fallback
    }
}

private val AM_PM_TIME_REGEX = Regex("""(\d{1,2}):(\d{2})\s*(AM|PM)""")
private val PLAIN_TIME_REGEX = Regex("""(\d{1,2}):(\d{2})""")

fun parseMinutesFromTimeString(raw: String?): Int? {
    if (raw.isNullOrBlank()) return null
    val trimmed = raw.trim().uppercase(Locale.ROOT)
    val amPm = AM_PM_TIME_REGEX.find(trimmed)
    if (amPm != null) {
        var hour = amPm.groupValues[1].toIntOrNull() ?: return null
        val minute = amPm.groupValues[2].toIntOrNull() ?: return null
        if (hour !in 1..12 || minute !in 0..59) return null
        val suffix = amPm.groupValues[3]
        if (suffix == "PM" && hour < 12) hour += 12
        if (suffix == "AM" && hour == 12) hour = 0
        return hour * 60 + minute
    }
    val plain = PLAIN_TIME_REGEX.find(trimmed) ?: return null
    val hour = plain.groupValues[1].toIntOrNull() ?: return null
    val minute = plain.groupValues[2].toIntOrNull() ?: return null
    if (hour !in 0..23 || minute !in 0..59) return null
    return hour * 60 + minute
}

fun format24HourTime(raw: String?): String {
    val minutes = parseMinutesFromTimeString(raw) ?: return raw ?: "—"
    val h = (minutes / 60).coerceIn(0, 23)
    val m = (minutes % 60).coerceIn(0, 59)
    return "%02d:%02d".format(Locale.US, h, m)
}

fun formatDurationBadge(startTime: String, endTime: String): String {
    val startMin = parseMinutesFromTimeString(startTime) ?: return ""
    val endMin = parseMinutesFromTimeString(endTime) ?: return ""
    val diff = (endMin - startMin).coerceAtLeast(0)
    if (diff == 0) return ""
    val hrs = diff / 60
    val mins = diff % 60
    return when {
        hrs > 0 && mins > 0 -> "${hrs}h ${mins}m"
        hrs > 0 -> "${hrs}h"
        else -> "${mins}m"
    }
}

// MARK: - Option 1 Split-Time Card Primitives (ScheduleTimelineCards)

internal val UNIFORM_CARD_MIN_HEIGHT = 98.dp

internal val IosMintColor: Color
    get() = if (ThemeState.isDark) Color(0xFF66D4CF) else Color(0xFF00C7BE)

internal val IosShiftedPurple: Color
    get() = Color(0xFFBF5AF2)

@Composable
internal fun TimelineSplitTimeColumn(
    primaryText: String,
    secondaryText: String? = null,
    captionText: String? = null,
    primaryColor: Color = TextPrimary,
    captionColor: Color = TextSecondary.copy(alpha = 0.70f)
) {
    Column(
        modifier = Modifier
            .widthIn(min = 60.dp)
            .padding(start = 16.dp, top = 9.dp, bottom = 9.dp),
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.Top
    ) {
        Text(
            text = primaryText,
            style = TextStyle(
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 13.5.sp,
                color = primaryColor,
                fontFeatureSettings = "tnum"
            ),
            textAlign = TextAlign.End,
            maxLines = 1
        )
        if (!secondaryText.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(1.dp))
            Text(
                text = secondaryText,
                style = TextStyle(
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 11.sp,
                    color = TextSecondary,
                    fontFeatureSettings = "tnum"
                ),
                textAlign = TextAlign.End,
                maxLines = 1
            )
        }
        if (!captionText.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = captionText,
                style = TextStyle(
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.5.sp,
                    color = captionColor,
                    fontFeatureSettings = "tnum"
                ),
                textAlign = TextAlign.End,
                maxLines = 1
            )
        }
    }
}

@Composable
fun TimelineAccentStripe(
    color: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .width(4.dp)
            .fillMaxHeight()
            .shadow(
                elevation = 4.dp,
                shape = RoundedCornerShape(2.5.dp),
                ambientColor = color.copy(alpha = 0.35f),
                spotColor = color.copy(alpha = 0.35f)
            )
            .clip(RoundedCornerShape(2.5.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(color, color.copy(alpha = 0.68f))
                )
            )
    )
}

data class AttendancePillStyle(
    val label: String,
    val icon: ImageVector,
    val tint: Color,
    val isEmphasized: Boolean
)

fun resolveAttendancePillStyle(
    attendanceStatus: String?,
    isHoliday: Boolean = attendanceStatus.equals("holiday", ignoreCase = true),
    isShifted: Boolean = false
): AttendancePillStyle {
    val parsedStatus = AttendanceStatus.fromValue(attendanceStatus)
    val isDark = ThemeState.isDark
    return when {
        isHoliday -> AttendancePillStyle("HOLIDAY", Icons.Default.WbSunny, NeonGreen, true)
        isShifted || parsedStatus == AttendanceStatus.SHIFTED ->
            AttendancePillStyle("Shifted", Icons.Default.SwapHoriz, IosShiftedPurple, true)
        parsedStatus == AttendanceStatus.PRESENT ->
            AttendancePillStyle("Present", Icons.Default.CheckCircle, Color(0xFF30D158), true)
        parsedStatus == AttendanceStatus.ABSENT ->
            AttendancePillStyle("Absent", Icons.Default.Cancel, Color(0xFFFF453A), true)
        parsedStatus == AttendanceStatus.CANCELLED ->
            AttendancePillStyle("Cancelled", Icons.Default.DoNotDisturbOn, if (isDark) Color(0xFFFF9F0A) else Color(0xFFFF9500), true)
        else -> AttendancePillStyle("Mark", Icons.Outlined.CheckCircle, if (isDark) Color(0xFF0A84FF) else Color(0xFF007AFF), false)
    }
}

@Composable
fun TimelineActionPillContent(
    text: String,
    icon: ImageVector,
    tint: Color,
    isEmphasized: Boolean = false,
    showChevron: Boolean = true,
    modifier: Modifier = Modifier
) {
    val labelTextColor = if (isEmphasized) tint else TextPrimary
    Row(
        modifier = modifier.padding(horizontal = 9.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(11.5.dp)
        )
        Text(
            text = text,
            fontSize = 11.sp,
            lineHeight = 14.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = InterFontFamily,
            color = labelTextColor,
            maxLines = 1
        )
        if (showChevron) {
            Icon(
                imageVector = Icons.Default.KeyboardArrowDown,
                contentDescription = null,
                tint = (if (isEmphasized) tint else TextSecondary).copy(alpha = 0.85f),
                modifier = Modifier.size(11.dp)
            )
        }
    }
}

@Composable
fun TimelineActionPillLabel(
    text: String,
    icon: ImageVector,
    tint: Color,
    isEmphasized: Boolean = false,
    showChevron: Boolean = true,
    isHidden: Boolean = false,
    onPillBounds: ((Rect) -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val pillMotion = rememberLiquidGlassButtonMotion(
        pressLift = 3.dp,
        maxTravel = 9.dp,
        dragResponse = 0.24f,
        stretchAmount = 0.065f,
        glowIntensity = 0.18f,
    )
    val pillModifier = modifier
        .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
        .graphicsLayer {
            with(pillMotion) { applyTransform() }
            if (isHidden) alpha = 0f
        }
    Box(
        modifier = pillModifier.then(
            if (onClick != null) {
                Modifier.liquidGlassButtonInput(
                    motion = pillMotion,
                    enabled = !isHidden,
                    consumesDrag = false,
                    contentDescription = text,
                    onClick = onClick
                )
            } else {
                Modifier
            }
        ),
        contentAlignment = Alignment.CenterEnd
    ) {
        Surface(
            modifier = Modifier
                .then(
                    if (onPillBounds != null) {
                        Modifier.onGloballyPositioned {
                            if (it.isAttached) onPillBounds(it.boundsInWindow())
                        }
                    } else Modifier
                )
                .clip(CircleShape)
                .liquidGlassButtonHighlight(pillMotion) { CircleShape },
            shape = CircleShape,
            color = tint.copy(alpha = if (isEmphasized) 0.17f else 0.14f),
            border = BorderStroke(0.75.dp, tint.copy(alpha = 0.34f))
        ) {
            TimelineActionPillContent(
                text = text,
                icon = icon,
                tint = tint,
                isEmphasized = isEmphasized,
                showChevron = showChevron
            )
        }
    }
}

@Composable
internal fun IosGlassCardContainer(
    cornerRadius: Dp,
    pressScale: Float = 0.985f,
    isLiveUnmarked: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val isDark = ThemeState.isDark
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) pressScale else 1.0f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 500f),
        label = "ios_glass_card_press"
    )
    val shape = remember(cornerRadius) { LiquidRoundedRectangle(cornerRadius) }
    // Match glass Glass.regular measured surface luminance (#202022 dark / #FFFFFF light)
    val surfaceColor = if (isDark) {
        if (ThemeState.wallpaperType == "default") Color(0xFF202022)
        else Color(0xFF1F1F22).copy(alpha = 0.74f)
    } else {
        Color.White
    }
    val borderBrush = remember(isDark, isLiveUnmarked) {
        if (isLiveUnmarked) {
            Brush.linearGradient(listOf(IosMintColor.copy(alpha = 0.44f), IosMintColor.copy(alpha = 0.36f)))
        } else if (isDark) {
            Brush.linearGradient(
                listOf(
                    Color.White.copy(alpha = 0.24f),
                    Color.White.copy(alpha = 0.08f),
                    Color.White.copy(alpha = 0.04f),
                    Color.White.copy(alpha = 0.14f)
                )
            )
        } else {
            Brush.linearGradient(
                listOf(
                    Color.White.copy(alpha = 0.95f),
                    Color.Black.copy(alpha = 0.07f),
                    Color.Black.copy(alpha = 0.05f),
                    Color.Black.copy(alpha = 0.08f)
                )
            )
        }
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .shadow(
                elevation = if (isDark) 8.dp else 4.dp,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = if (isDark) 0.34f else 0.07f),
                spotColor = Color.Black.copy(alpha = if (isDark) 0.34f else 0.07f)
            )
            .clip(shape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        shape = shape,
        color = surfaceColor,
        border = BorderStroke(if (isLiveUnmarked) 1.dp else 0.8.dp, borderBrush)
    ) {
        Box {
            if (isDark) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.04f),
                                    Color.Transparent
                                ),
                                endY = 64f
                            )
                        )
                )
            }
            content()
        }
    }
}

@Composable
internal fun Option1CardContainer(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isLiveUnmarked: Boolean = false,
    content: @Composable () -> Unit
) = IosGlassCardContainer(
    cornerRadius = 32.dp,
    pressScale = 0.985f,
    isLiveUnmarked = isLiveUnmarked,
    onClick = onClick,
    modifier = modifier,
    content = content
)
