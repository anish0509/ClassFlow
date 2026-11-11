package com.anish18.classflow.features.coursedetails

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Warning
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anish18.classflow.core.data.model.CourseAttachment
import com.anish18.classflow.core.designsystem.components.GlassTextButton
import com.anish18.classflow.core.designsystem.components.IosAttendanceRing
import com.anish18.classflow.core.designsystem.components.LiquidCard
import com.anish18.classflow.core.designsystem.components.LiquidIconButton
import com.anish18.classflow.core.designsystem.components.LiquidSlider
import com.anish18.classflow.core.designsystem.components.calculateBunkForecast
import com.anish18.classflow.core.designsystem.theme.CardBackground
import com.anish18.classflow.core.designsystem.theme.FrostedGlassBorder
import com.anish18.classflow.core.designsystem.theme.InterFontFamily
import com.anish18.classflow.core.designsystem.theme.NeonBlue
import com.anish18.classflow.core.designsystem.theme.NeonGreen
import com.anish18.classflow.core.designsystem.theme.NeonRed
import com.anish18.classflow.core.designsystem.theme.TextMuted
import com.anish18.classflow.core.designsystem.theme.TextPrimary
import com.anish18.classflow.core.designsystem.theme.TextSecondary
import com.anish18.classflow.core.designsystem.theme.ThemeState
import com.anish18.classflow.core.designsystem.theme.WaterBlue
import kotlin.math.roundToInt

/**
 * 1:1 iOS Attendance Status Card with Animated Ring, Attended/Missed/Held metrics,
 * Interactive Target Goal Slider (50%..95%) + 75/80/85% Preset Pills, and live Bunk Forecast banner.
 */
@Composable
fun CourseAttendanceStatusCard(
    presentCount: Int,
    absentCount: Int,
    totalClasses: Int,
    attendancePct: Int,
    targetGoal: Int,
    courseColor: Color,
    onGoalChanged: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    var draftGoal by remember(targetGoal) { mutableIntStateOf(targetGoal.coerceIn(50, 95)) }
    LaunchedEffect(targetGoal) {
        draftGoal = targetGoal.coerceIn(50, 95)
    }

    val forecast = remember(presentCount, totalClasses, draftGoal) {
        calculateBunkForecast(presentCount, totalClasses, draftGoal)
    }
    val isBelowGoal = totalClasses > 0 && attendancePct < draftGoal
    val isDark = ThemeState.isDark

    LiquidCard(
        modifier = modifier.fillMaxWidth(),
        hazeEnabled = false
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Attendance Status",
                    color = TextPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = InterFontFamily
                )

                Surface(
                    shape = CircleShape,
                    color = courseColor.copy(alpha = 0.14f),
                    border = BorderStroke(0.8.dp, courseColor.copy(alpha = 0.35f))
                ) {
                    Text(
                        text = "Goal $draftGoal%",
                        style = TextStyle(
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = courseColor,
                            fontFeatureSettings = "tnum"
                        ),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            // Ring + 3-column metrics
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                IosAttendanceRing(
                    percentage = attendancePct,
                    totalClasses = totalClasses,
                    targetGoal = draftGoal,
                    size = 76.dp,
                    strokeWidth = 6.5.dp
                )

                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(48.dp)
                        .background(if (isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.08f))
                )

                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    AttendanceMetricColumn(
                        label = "Attended",
                        value = "$presentCount",
                        tint = Color(0xFF34C759)
                    )
                    AttendanceMetricColumn(
                        label = "Missed",
                        value = "$absentCount",
                        tint = Color(0xFFFF3B30)
                    )
                    AttendanceMetricColumn(
                        label = "Held",
                        value = "$totalClasses",
                        tint = TextPrimary
                    )
                }
            }

            HorizontalDivider(
                color = if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.06f)
            )

            // Interactive Goal Slider Card (50% - 95%) + Quick Presets (75%, 80%, 85%) matching iOS CourseDetailView
            val haptic = LocalHapticFeedback.current
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (isDark) Color.White.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.045f))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Tune,
                            contentDescription = null,
                            tint = TextSecondary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Target Goal",
                            color = TextSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = InterFontFamily
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(75, 80, 85).forEach { preset ->
                            val isSelected = draftGoal == preset
                            Surface(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        draftGoal = preset
                                        onGoalChanged(preset)
                                    },
                                shape = CircleShape,
                                color = if (isSelected) {
                                    courseColor
                                } else {
                                    if (isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.07f)
                                }
                            ) {
                                Text(
                                    text = "$preset%",
                                    style = TextStyle(
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        color = if (isSelected) Color.White else TextSecondary,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("50%", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                    LiquidSlider(
                        value = draftGoal.toFloat(),
                        onValueChange = { raw ->
                            val snapped = raw.roundToInt().coerceIn(50, 95)
                            if (snapped != draftGoal) {
                                draftGoal = snapped
                            }
                        },
                        onValueChangeFinished = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onGoalChanged(draftGoal)
                        },
                        valueRange = 50f..95f,
                        accentColor = courseColor,
                        modifier = Modifier.weight(1f)
                    )
                    Text("95%", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                }
            }

            // Live Bunk Forecast Advice Banner
            val bannerTint = when {
                totalClasses == 0 -> WaterBlue
                isBelowGoal -> NeonRed
                else -> NeonGreen
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(bannerTint.copy(alpha = if (isDark) 0.12f else 0.08f), RoundedCornerShape(16.dp))
                    .border(0.8.dp, bannerTint.copy(alpha = 0.28f), RoundedCornerShape(16.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (isBelowGoal) Icons.Default.Warning else Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = bannerTint,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = forecast.adviceMessage,
                    color = TextPrimary.copy(alpha = 0.90f),
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                    fontFamily = InterFontFamily,
                    lineHeight = 17.sp
                )
            }
        }
    }
}

@Composable
private fun AttendanceMetricColumn(
    label: String,
    value: String,
    tint: Color
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = value,
            style = TextStyle(
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = tint,
                fontFeatureSettings = "tnum"
            )
        )
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            fontFamily = InterFontFamily,
            color = TextMuted
        )
    }
}

/**
 * 1:1 iOS Card 6: Files & Attachments with upload trigger and delete alert callback.
 */
@Composable
fun CourseAttachmentsCard(
    attachments: List<CourseAttachment>,
    courseColor: Color,
    onUploadClick: () -> Unit,
    onOpenAttachment: (CourseAttachment) -> Unit,
    onDeleteAttachmentClick: (CourseAttachment) -> Unit,
    onShareAttachmentClick: ((CourseAttachment) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    LiquidCard(
        modifier = modifier.fillMaxWidth(),
        hazeEnabled = false
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.AttachFile,
                        contentDescription = null,
                        tint = courseColor,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Files & Attachments",
                        color = TextPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = InterFontFamily
                    )
                }

                GlassTextButton(onClick = onUploadClick) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Default.Add, null, tint = WaterBlue, modifier = Modifier.size(15.dp))
                        Text("Attach File", color = WaterBlue, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            if (attachments.isEmpty()) {
                Text(
                    text = "No notes, slides, or PDFs uploaded yet.\nTap + Attach File to add files to this course.",
                    color = TextMuted,
                    fontSize = 12.5.sp,
                    fontFamily = InterFontFamily,
                    lineHeight = 18.sp
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    attachments.forEach { attachment ->
                        val isPdf = attachment.fileType.equals("pdf", ignoreCase = true)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(CardBackground.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                                .border(1.dp, FrostedGlassBorder.copy(alpha = 0.16f), RoundedCornerShape(14.dp))
                                .clickable { onOpenAttachment(attachment) }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = if (isPdf) Icons.Default.Description else Icons.Default.Image,
                                    contentDescription = null,
                                    tint = if (isPdf) NeonRed else NeonBlue,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = attachment.fileName,
                                        color = TextPrimary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        fontFamily = InterFontFamily,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (!attachment.attachedDate.isNullOrBlank()) {
                                        Text(
                                            text = attachment.attachedDate,
                                            color = TextMuted,
                                            fontSize = 11.sp,
                                            fontFamily = InterFontFamily
                                        )
                                    }
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (onShareAttachmentClick != null) {
                                    LiquidIconButton(
                                        icon = Icons.Default.Share,
                                        contentDescription = "Share Attachment",
                                        onClick = { onShareAttachmentClick(attachment) },
                                        size = 30.dp,
                                        iconSize = 15.dp,
                                        tint = WaterBlue
                                    )
                                }
                                LiquidIconButton(
                                    icon = Icons.Default.Delete,
                                    contentDescription = "Delete Attachment",
                                    onClick = { onDeleteAttachmentClick(attachment) },
                                    size = 30.dp,
                                    iconSize = 15.dp,
                                    tint = NeonRed.copy(alpha = 0.85f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * 1:1 iOS Card 7: Destructive Delete Course trigger card.
 */
@Composable
fun CourseDeleteSectionCard(
    onDeleteCourseClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = ThemeState.isDark
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onDeleteCourseClick),
        shape = RoundedCornerShape(20.dp),
        color = NeonRed.copy(alpha = if (isDark) 0.14f else 0.09f),
        border = BorderStroke(0.8.dp, NeonRed.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 15.dp, horizontal = 16.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Delete,
                contentDescription = null,
                tint = NeonRed,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Delete Course",
                color = NeonRed,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = InterFontFamily
            )
        }
    }
}
