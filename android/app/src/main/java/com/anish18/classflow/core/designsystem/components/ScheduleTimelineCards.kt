package com.anish18.classflow.core.designsystem.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DoNotDisturbOn
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anish18.classflow.core.data.model.AttendanceStatus
import com.anish18.classflow.core.data.model.ClassSession
import com.anish18.classflow.core.data.model.Course
import com.anish18.classflow.core.data.model.Exam
import com.anish18.classflow.core.data.model.Task
import com.anish18.classflow.core.designsystem.glass.agsl.shapes.LiquidRoundedRectangle
import com.anish18.classflow.core.designsystem.theme.InterFontFamily
import com.anish18.classflow.core.designsystem.theme.NeonGreen
import com.anish18.classflow.core.designsystem.theme.NeonOrange
import com.anish18.classflow.core.designsystem.theme.NeonRed
import com.anish18.classflow.core.designsystem.theme.TextPrimary
import com.anish18.classflow.core.designsystem.theme.TextSecondary
import com.anish18.classflow.core.designsystem.theme.ThemeState
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.floor

// MARK: - Shared Pure Formatters & Forecast Math

fun parseHexColorSafe(hex: String?, fallback: Color = Color(0xFF007AFF)): Color {
    if (hex.isNullOrBlank()) return fallback
    return try {
        Color(android.graphics.Color.parseColor(hex))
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

data class BunkForecast(
    val badgeText: String,
    val badgeColor: Color,
    val adviceMessage: String,
    val safeBunks: Int,
    val mustAttend: Int
)

fun calculateBunkForecast(attended: Int, held: Int, targetGoal: Int): BunkForecast {
    val goal = targetGoal.coerceIn(1, 100)
    if (held <= 0) {
        return BunkForecast(
            badgeText = "Target $goal%",
            badgeColor = Color(0xFF8E8E93),
            adviceMessage = "No classes held yet. Keep your goal at $goal% once classes begin.",
            safeBunks = 0,
            mustAttend = 0
        )
    }
    val p = goal / 100.0
    val currentRatio = attended.toDouble() / held.toDouble()
    return if (currentRatio >= p) {
        val safeBunks = floor((attended.toDouble() / p) - held.toDouble()).toInt().coerceAtLeast(0)
        val badgeColor = Color(0xFF33D17A)
        if (safeBunks > 0) {
            BunkForecast(
                badgeText = "Safe +$safeBunks",
                badgeColor = badgeColor,
                adviceMessage = "On track! You can safely skip $safeBunks upcoming class${if (safeBunks == 1) "" else "es"} and still stay ≥$goal%.",
                safeBunks = safeBunks,
                mustAttend = 0
            )
        } else {
            BunkForecast(
                badgeText = "On Target",
                badgeColor = Color(0xFFFF9E29),
                adviceMessage = "Right on your $goal% goal. Attending your next class keeps a healthy buffer.",
                safeBunks = 0,
                mustAttend = 0
            )
        }
    } else if (goal >= 100) {
        BunkForecast(
            badgeText = "Below 100%",
            badgeColor = Color(0xFFFF453A),
            adviceMessage = "100% requires perfect attendance. No missed classes can recover 100%.",
            safeBunks = 0,
            mustAttend = 0
        )
    } else {
        val denominator = (1.0 - p).coerceAtLeast(0.01)
        val mustAttend = ceil(((p * held.toDouble()) - attended.toDouble()) / denominator).toInt().coerceAtLeast(1)
        BunkForecast(
            badgeText = "Attend $mustAttend",
            badgeColor = Color(0xFFF25C5C),
            adviceMessage = "Attend the next $mustAttend consecutive class${if (mustAttend == 1) "" else "es"} to climb back above $goal%.",
            safeBunks = 0,
            mustAttend = mustAttend
        )
    }
}

// MARK: - Option 1 Split-Time Card Primitives (ScheduleTimelineCards)

private val UNIFORM_CARD_MIN_HEIGHT = 98.dp

private val IosMintColor: Color
    get() = if (ThemeState.isDark) Color(0xFF66D4CF) else Color(0xFF00C7BE)

private val IosShiftedPurple: Color
    get() = Color(0xFFBF5AF2)

@Composable
private fun TimelineSplitTimeColumn(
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
                .then(pillMotion.highlightModifier { CircleShape }),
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
private fun IosGlassCardContainer(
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
private fun Option1CardContainer(
    isLiveUnmarked: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) = IosGlassCardContainer(
    cornerRadius = 32.dp,
    pressScale = 0.985f,
    isLiveUnmarked = isLiveUnmarked,
    onClick = onClick,
    modifier = modifier,
    content = content
)

// MARK: - 1. Class Session Option 1 Split-Time Card (ScheduleTimelineCards ClassSessionGlassCard)

@Composable
fun ClassSessionGlassCard(
    session: ClassSession,
    course: Course?,
    attendanceStatus: String?,
    shiftedFromLabel: String? = null,
    isHoliday: Boolean = attendanceStatus.equals("holiday", ignoreCase = true),
    isShiftedAway: Boolean = false,
    shiftedNote: String? = null,
    selectedDate: LocalDate = LocalDate.now(),
    isActionPillHidden: Boolean = false,
    onCardClick: () -> Unit,
    onActionPillClick: () -> Unit,
    onPillBounds: (Rect) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val isShifted = isShiftedAway || attendanceStatus.equals("shifted", ignoreCase = true) || !shiftedFromLabel.isNullOrBlank() || !shiftedNote.isNullOrBlank()
    val stripeColor = when {
        isHoliday -> NeonGreen
        isShifted -> IosShiftedPurple
        else -> parseHexColorSafe(course?.color, Color(0xFF007AFF))
    }

    val courseName = course?.name ?: "Course"
    val courseCode = course?.shortName?.trim().orEmpty()
    val professor = course?.professor?.trim()?.takeIf { it.isNotBlank() }
    val room = (session.room?.takeIf { it.isNotBlank() } ?: course?.room?.takeIf { it.isNotBlank() })?.trim()

    val start24 = format24HourTime(session.startTime)
    val end24 = format24HourTime(session.endTime)
    val duration = formatDurationBadge(session.startTime, session.endTime)

    val isToday = selectedDate == LocalDate.now()
    val isLiveNow = remember(selectedDate, session.startTime, session.endTime) {
        if (!isToday) false
        else {
            val nowMin = LocalTime.now().hour * 60 + LocalTime.now().minute
            val s = parseMinutesFromTimeString(session.startTime) ?: -1
            val e = parseMinutesFromTimeString(session.endTime) ?: -1
            nowMin in s until e
        }
    }

    val parsedStatus = AttendanceStatus.fromValue(attendanceStatus)
    val isLiveUnmarked = isLiveNow && parsedStatus == null && !isHoliday && !isShiftedAway

    val metaLine = remember(courseCode, room) {
        listOfNotNull(
            courseCode.takeIf { it.isNotEmpty() },
            room?.takeIf { it.isNotEmpty() }
        ).joinToString(" • ")
    }

    val resolvedShiftNote = shiftedNote ?: shiftedFromLabel?.let { raw ->
        if (raw.startsWith("To ", ignoreCase = true)) "Shifted ${raw.replaceFirst("To ", "to ")}"
        else "Shifted from $raw • $start24–$end24"
    }

    val pillStyle = resolveAttendancePillStyle(
        attendanceStatus = attendanceStatus,
        isHoliday = isHoliday,
        isShifted = isShifted || isShiftedAway
    )
    val pillLabel = pillStyle.label
    val pillIcon = pillStyle.icon
    val pillTint = pillStyle.tint
    val isPillMarked = pillStyle.isEmphasized

    Option1CardContainer(
        isLiveUnmarked = isLiveUnmarked,
        onClick = onCardClick,
        modifier = modifier.alpha(if (isShiftedAway || isHoliday) 0.65f else 1f)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = UNIFORM_CARD_MIN_HEIGHT)
                .height(IntrinsicSize.Min)
        ) {
            TimelineSplitTimeColumn(
                primaryText = start24,
                secondaryText = end24,
                captionText = if (isLiveUnmarked) "LIVE" else duration.takeIf { it.isNotEmpty() },
                primaryColor = if (isLiveUnmarked) IosMintColor else TextPrimary,
                captionColor = if (isLiveUnmarked) IosMintColor else TextSecondary.copy(alpha = 0.65f)
            )

            TimelineAccentStripe(
                color = stripeColor,
                modifier = Modifier.padding(start = 8.dp, top = 14.dp, bottom = 14.dp)
            )

            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 10.dp, end = 16.dp, top = 9.dp, bottom = 9.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 21.dp)
                            .padding(end = 92.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (metaLine.isNotEmpty()) {
                            Text(
                                text = metaLine,
                                fontSize = 11.sp,
                                lineHeight = 14.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = InterFontFamily,
                                color = stripeColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (isLiveUnmarked) {
                            Surface(
                                shape = CircleShape,
                                color = IosMintColor.copy(alpha = 0.14f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.5.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(5.dp)
                                            .clip(CircleShape)
                                            .background(IosMintColor)
                                    )
                                    Text(
                                        text = "LIVE",
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontFamily = InterFontFamily,
                                        color = IosMintColor
                                    )
                                }
                            }
                        }
                    }

                    Text(
                        text = courseName,
                        fontSize = 15.sp,
                        lineHeight = 18.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = InterFontFamily,
                        color = TextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 1.dp, end = 4.dp)
                    )

                    if (professor != null) {
                        Row(
                            modifier = Modifier.padding(top = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.AccountCircle,
                                contentDescription = null,
                                tint = TextSecondary,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = professor,
                                fontSize = 11.5.sp,
                                lineHeight = 14.sp,
                                fontWeight = FontWeight.Medium,
                                fontFamily = InterFontFamily,
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (!resolvedShiftNote.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = IosShiftedPurple.copy(alpha = 0.14f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.SwapHoriz,
                                    contentDescription = null,
                                    tint = Color(0xFFC773FA),
                                    modifier = Modifier.size(11.5.dp)
                                )
                                Text(
                                    text = resolvedShiftNote,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFamily = InterFontFamily,
                                    color = Color(0xFFC773FA),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                if (isHoliday) {
                    Surface(
                        modifier = Modifier.align(Alignment.TopEnd),
                        shape = CircleShape,
                        color = NeonGreen.copy(alpha = 0.16f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.WbSunny,
                                contentDescription = null,
                                tint = NeonGreen,
                                modifier = Modifier.size(10.5.dp)
                            )
                            Text(
                                text = "HOLIDAY",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = InterFontFamily,
                                color = NeonGreen
                            )
                        }
                    }
                } else {
                    TimelineActionPillLabel(
                        text = pillLabel,
                        icon = pillIcon,
                        tint = pillTint,
                        isEmphasized = isPillMarked,
                        showChevron = true,
                        isHidden = isActionPillHidden,
                        onPillBounds = onPillBounds,
                        onClick = onActionPillClick,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset(y = (-12).dp)
                    )
                }
            }
        }
    }
}

// MARK: - 2. Task / Assignment Option 1 Split-Time Card (ScheduleTimelineCards TaskTimelineGlassCard)

@Composable
fun TaskTimelineGlassCard(
    task: Task,
    course: Course?,
    isOverdue: Boolean = false,
    isActionPillHidden: Boolean = false,
    onToggleComplete: () -> Unit,
    onMoreClick: () -> Unit,
    onPillBounds: (Rect) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val isCompleted = task.status.equals("completed", ignoreCase = true)
    val isHighPriority = !isCompleted && !isOverdue && task.priority.equals("high", ignoreCase = true)
    val accentColor = when {
        isCompleted -> NeonGreen
        isOverdue -> NeonRed
        else -> parseHexColorSafe(course?.color, NeonOrange)
    }

    val timeColumnPrimary = task.dueTime?.takeIf { it.isNotBlank() }?.let { format24HourTime(it) } ?: "ANY"
    val timeColumnSecondary = remember(task.dueDate, task.dueTime) {
        val todayStr = LocalDate.now().toString()
        val due = task.dueDate?.trim()
        if (!due.isNullOrBlank() && due != todayStr) {
            try {
                LocalDate.parse(due).format(DateTimeFormatter.ofPattern("d MMM", Locale.US))
            } catch (_: Exception) { due }
        } else if (!task.dueTime.isNullOrBlank()) {
            "Due"
        } else {
            "Today"
        }
    }
    val timeColumnCaption = when {
        isCompleted -> "DONE"
        isOverdue -> "LATE"
        else -> null
    }

    val metaLine = remember(course?.shortName, isCompleted, isOverdue, isHighPriority, task.priority) {
        buildList {
            add("TASK")
            course?.shortName?.takeIf { it.isNotBlank() }?.let { add(it) }
            if (!isCompleted && !isOverdue && !isHighPriority) {
                task.priority.takeIf { it.isNotBlank() }?.let { add(it.uppercase(Locale.US)) }
            }
        }.joinToString(" • ")
    }

    val pillTint = if (isCompleted) NeonGreen else accentColor
    val density = LocalDensity.current
    val fallbackCheckCenterYPx = with(density) { 33.dp.toPx() }
    val checkTapSize = 38.dp
    val checkTapHalfPx = with(density) { (checkTapSize / 2).toPx() }
    var boxTopInWindowY by remember { mutableFloatStateOf(0f) }
    var checkCenterInBoxY by remember { mutableFloatStateOf(fallbackCheckCenterYPx) }
    val checkboxLabel = if (isCompleted) "Mark task pending" else "Mark task completed"

    Option1CardContainer(
        onClick = onMoreClick,
        modifier = modifier.alpha(if (isCompleted) 0.68f else 1.0f)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = UNIFORM_CARD_MIN_HEIGHT)
                .height(IntrinsicSize.Min)
        ) {
            TimelineSplitTimeColumn(
                primaryText = timeColumnPrimary,
                secondaryText = timeColumnSecondary,
                captionText = timeColumnCaption,
                primaryColor = if (!isCompleted && isOverdue) NeonRed else TextPrimary,
                captionColor = if (isCompleted) NeonGreen else NeonRed
            )

            TimelineAccentStripe(
                color = accentColor,
                modifier = Modifier.padding(start = 8.dp, top = 14.dp, bottom = 14.dp)
            )

            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 16.dp, top = 9.dp, bottom = 9.dp)
                    .onGloballyPositioned { coords ->
                        boxTopInWindowY = coords.positionInWindow().y
                    }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 21.dp)
                            .padding(end = 92.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = metaLine,
                            fontSize = 11.sp,
                            lineHeight = 14.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = InterFontFamily,
                            color = accentColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )

                        if ((!isCompleted && isOverdue) || isHighPriority) {
                            val badgeColor = if (isOverdue) NeonRed else NeonOrange
                            val badgeText = if (isOverdue) "OVERDUE" else "HIGH"
                            Surface(
                                shape = CircleShape,
                                color = badgeColor.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = badgeText,
                                    fontSize = 9.5.sp,
                                    lineHeight = 12.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontFamily = InterFontFamily,
                                    color = badgeColor,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.5.dp)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.padding(top = 1.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Icon(
                            imageVector = if (isCompleted) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                            contentDescription = null,
                            tint = if (isCompleted) NeonGreen else accentColor,
                            modifier = Modifier
                                .size(18.dp)
                                .onGloballyPositioned { coords ->
                                    checkCenterInBoxY = (coords.positionInWindow().y - boxTopInWindowY) + (coords.size.height / 2f)
                                }
                        )

                        Text(
                            text = task.title,
                            fontSize = 15.sp,
                            lineHeight = 18.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = InterFontFamily,
                            color = if (isCompleted) TextSecondary else TextPrimary,
                            textDecoration = if (isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (!task.description.isNullOrBlank()) {
                        Text(
                            text = task.description,
                            fontSize = 11.5.sp,
                            lineHeight = 14.sp,
                            fontWeight = FontWeight.Medium,
                            fontFamily = InterFontFamily,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 5.dp)
                        )
                    } else if (!course?.name.isNullOrBlank()) {
                        val linkedCourseName = course?.name.orEmpty()
                        Row(
                            modifier = Modifier.padding(top = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Book,
                                contentDescription = null,
                                tint = TextSecondary,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = linkedCourseName,
                                fontSize = 11.5.sp,
                                lineHeight = 14.sp,
                                fontWeight = FontWeight.Medium,
                                fontFamily = InterFontFamily,
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Expanded checkbox hit target aligned to the inline 18.dp icon without inflating card height.
                Box(
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                x = 0,
                                y = (checkCenterInBoxY - checkTapHalfPx).toInt().coerceAtLeast(0)
                            )
                        }
                        .size(checkTapSize)
                        .clip(CircleShape)
                        .semantics {
                            role = Role.Checkbox
                            contentDescription = checkboxLabel
                            toggleableState = if (isCompleted) ToggleableState.On else ToggleableState.Off
                        }
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onToggleComplete
                        )
                )

                TimelineActionPillLabel(
                    text = if (isCompleted) "Done" else "Mark",
                    icon = if (isCompleted) Icons.Default.CheckCircle else Icons.Outlined.CheckCircle,
                    tint = pillTint,
                    isEmphasized = isCompleted,
                    showChevron = true,
                    isHidden = isActionPillHidden,
                    onPillBounds = onPillBounds,
                    onClick = onMoreClick,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(y = (-12).dp)
                )
            }
        }
    }
}

// MARK: - 3. Exam / Test Option 1 Split-Time Card (ScheduleTimelineCards ExamTimelineGlassCard)

@Composable
fun ExamTimelineGlassCard(
    exam: Exam,
    course: Course?,
    isActionPillHidden: Boolean = false,
    @Suppress("UNUSED_PARAMETER") onToggleComplete: () -> Unit,
    onMoreClick: () -> Unit,
    onPillBounds: (Rect) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val isDark = ThemeState.isDark
    val pinkAccent = if (isDark) Color(0xFFFF375F) else Color(0xFFFF2D55)
    val accentColor = if (exam.isCompleted) NeonGreen else pinkAccent

    val (startTimeText, endTimeText) = remember(exam.examTime) {
        val trimmed = exam.examTime.trim()
        val parts = trimmed.split("-", "–").map { it.trim() }.filter { it.isNotEmpty() }
        when {
            parts.size >= 2 -> format24HourTime(parts[0]) to format24HourTime(parts[1])
            parts.size == 1 -> format24HourTime(parts[0]) to null
            else -> "EXAM" to null
        }
    }

    val metaLine = remember(exam.examType, course?.shortName, exam.location) {
        buildList {
            add(exam.examType.uppercase())
            course?.shortName?.takeIf { it.isNotBlank() }?.let { add(it) }
            exam.location?.takeIf { it.isNotBlank() }?.let { add(it) }
        }.joinToString(" • ")
    }

    val titleText = remember(course?.name, exam.title) {
        if (course != null && course.name.isNotBlank()) "${course.name}: ${exam.title}" else exam.title
    }

    Option1CardContainer(
        onClick = onMoreClick,
        modifier = modifier.alpha(if (exam.isCompleted) 0.68f else 1.0f)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = UNIFORM_CARD_MIN_HEIGHT)
                .height(IntrinsicSize.Min)
        ) {
            TimelineSplitTimeColumn(
                primaryText = startTimeText,
                secondaryText = endTimeText,
                captionText = if (exam.isCompleted) "DONE" else "EXAM",
                primaryColor = TextPrimary,
                captionColor = accentColor
            )

            TimelineAccentStripe(
                color = accentColor,
                modifier = Modifier.padding(start = 8.dp, top = 14.dp, bottom = 14.dp)
            )

            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 10.dp, end = 16.dp, top = 9.dp, bottom = 9.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 21.dp)
                            .padding(end = 92.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = metaLine,
                            fontSize = 11.sp,
                            lineHeight = 14.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = InterFontFamily,
                            color = accentColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Text(
                        text = titleText,
                        fontSize = 15.sp,
                        lineHeight = 18.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = InterFontFamily,
                        color = if (exam.isCompleted) TextSecondary else TextPrimary,
                        textDecoration = if (exam.isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 1.dp, end = 4.dp)
                    )

                    if (!exam.notes.isNullOrBlank()) {
                        Text(
                            text = exam.notes,
                            fontSize = 11.5.sp,
                            lineHeight = 14.sp,
                            fontWeight = FontWeight.Medium,
                            fontFamily = InterFontFamily,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 5.dp)
                        )
                    }
                }

                TimelineActionPillLabel(
                    text = if (exam.isCompleted) "Done" else "Mark",
                    icon = if (exam.isCompleted) Icons.Default.CheckCircle else Icons.Outlined.CheckCircle,
                    tint = accentColor,
                    isEmphasized = exam.isCompleted,
                    showChevron = true,
                    isHidden = isActionPillHidden,
                    onPillBounds = onPillBounds,
                    onClick = onMoreClick,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(y = (-12).dp)
                )
            }
        }
    }
}

// MARK: - 4. Course Card (CoursesView CourseAttendanceGlassCard)

@Composable
fun CourseAttendanceGlassCard(
    course: Course,
    attended: Int,
    held: Int,
    percentage: Int,
    targetGoal: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val courseColor = parseHexColorSafe(course.color, Color(0xFF007AFF))
    val forecast = remember(attended, held, targetGoal) {
        calculateBunkForecast(attended, held, targetGoal)
    }

    val badgeIcon = when {
        held == 0 -> Icons.Default.RadioButtonUnchecked
        forecast.mustAttend > 0 -> Icons.Default.Warning
        forecast.safeBunks == 0 -> Icons.Default.CheckCircle
        else -> Icons.Default.VerifiedUser
    }

    IosGlassCardContainer(
        cornerRadius = 32.dp,
        pressScale = 0.98f,
        onClick = onClick,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = UNIFORM_CARD_MIN_HEIGHT)
                .height(IntrinsicSize.Min)
                .padding(start = 14.dp, end = 16.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 4.dp Left Vertical Gradient Accent Stripe (aligned with Home cards & 32dp corners)
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .fillMaxHeight()
                    .padding(vertical = 4.dp)
                    .shadow(
                        elevation = 4.dp,
                        shape = RoundedCornerShape(2.5.dp),
                        ambientColor = courseColor.copy(alpha = 0.40f),
                        spotColor = courseColor.copy(alpha = 0.40f)
                    )
                    .clip(RoundedCornerShape(2.5.dp))
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(courseColor, courseColor.copy(alpha = 0.70f))
                        )
                    )
            )

            Spacer(modifier = Modifier.width(11.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.5.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    if (course.shortName.isNotBlank()) {
                        Surface(
                            shape = CircleShape,
                            color = courseColor.copy(alpha = 0.16f),
                            border = BorderStroke(0.6.dp, courseColor.copy(alpha = 0.30f))
                        ) {
                            Text(
                                text = course.shortName,
                                fontSize = 10.5.sp,
                                lineHeight = 13.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = InterFontFamily,
                                color = courseColor,
                                modifier = Modifier.padding(horizontal = 7.5.dp, vertical = 2.5.dp)
                            )
                        }
                    }

                    Surface(
                        shape = CircleShape,
                        color = forecast.badgeColor.copy(alpha = 0.15f),
                        border = BorderStroke(0.6.dp, forecast.badgeColor.copy(alpha = 0.28f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 7.5.dp, vertical = 2.5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.5.dp)
                        ) {
                            Icon(
                                imageVector = badgeIcon,
                                contentDescription = null,
                                tint = forecast.badgeColor,
                                modifier = Modifier.size(10.5.dp)
                            )
                            Text(
                                text = forecast.badgeText,
                                fontSize = 10.5.sp,
                                lineHeight = 13.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = InterFontFamily,
                                color = forecast.badgeColor,
                                maxLines = 1
                            )
                        }
                    }
                }

                Text(
                    text = course.name,
                    fontSize = 15.sp,
                    lineHeight = 18.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = InterFontFamily,
                    color = TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (course.professor.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.5.dp),
                            modifier = Modifier.weight(1f, fill = false)
                        ) {
                            Icon(
                                imageVector = Icons.Default.AccountCircle,
                                contentDescription = null,
                                tint = TextSecondary,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = course.professor,
                                fontSize = 11.5.sp,
                                lineHeight = 14.sp,
                                fontWeight = FontWeight.Medium,
                                fontFamily = InterFontFamily,
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (held > 0) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CheckCircle,
                                contentDescription = null,
                                tint = TextSecondary,
                                modifier = Modifier.size(11.5.dp)
                            )
                            Text(
                                text = "$attended/$held attended",
                                style = TextStyle(
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 11.5.sp,
                                    lineHeight = 14.sp,
                                    color = TextSecondary,
                                    fontFeatureSettings = "tnum"
                                ),
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            AttendanceProgressRing(
                percentage = percentage,
                totalClasses = held,
                targetGoal = targetGoal,
                size = 52.dp,
                strokeWidth = 5.dp
            )

            Spacer(modifier = Modifier.width(5.dp))

            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = "Open course details",
                tint = TextSecondary.copy(alpha = 0.45f),
                modifier = Modifier.size(14.dp)
            )
        }
    }
}
