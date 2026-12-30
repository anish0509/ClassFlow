package com.anish18.classflow.core.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anish18.classflow.core.data.model.AttendanceStatus
import com.anish18.classflow.core.data.model.ClassSession
import com.anish18.classflow.core.data.model.Course
import com.anish18.classflow.core.designsystem.theme.InterFontFamily
import com.anish18.classflow.core.designsystem.theme.NeonGreen
import com.anish18.classflow.core.designsystem.theme.TextPrimary
import com.anish18.classflow.core.designsystem.theme.TextSecondary
import java.time.LocalDate
import java.time.LocalTime

// MARK: - 1. Class Session Option 1 Split-Time Card (ScheduleTimelineCards ClassSessionGlassCard)

@Composable
fun ClassSessionGlassCard(
    session: ClassSession,
    course: Course?,
    attendanceStatus: String?,
    onCardClick: () -> Unit,
    onActionPillClick: () -> Unit,
    modifier: Modifier = Modifier,
    shiftedFromLabel: String? = null,
    isHoliday: Boolean = attendanceStatus.equals("holiday", ignoreCase = true),
    isShiftedAway: Boolean = false,
    shiftedNote: String? = null,
    selectedDate: LocalDate = LocalDate.now(),
    isActionPillHidden: Boolean = false,
    onPillBounds: (Rect) -> Unit = {}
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
