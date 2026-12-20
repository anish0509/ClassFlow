package com.anish18.classflow.features.coursedetails

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TrackChanges
import androidx.compose.material.icons.filled.UnfoldMore
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anish18.classflow.core.data.model.CourseAttachment
import com.anish18.classflow.core.data.model.Exam
import com.anish18.classflow.core.data.model.SyllabusTopic
import com.anish18.classflow.core.designsystem.components.IosAttendanceRing
import com.anish18.classflow.core.designsystem.components.LiquidDialog
import com.anish18.classflow.core.designsystem.components.LiquidFormDivider
import com.anish18.classflow.core.designsystem.components.LiquidFormSection
import com.anish18.classflow.core.designsystem.components.LiquidFormTextRow
import com.anish18.classflow.core.designsystem.components.LiquidSheetTopBar
import com.anish18.classflow.core.designsystem.components.LocalBackdrop
import com.anish18.classflow.core.designsystem.components.LocalLiquidDialogDismiss
import com.anish18.classflow.core.designsystem.components.LocalLiquidGlassBackdrop
import com.anish18.classflow.core.designsystem.components.calculateBunkForecast
import com.anish18.classflow.core.designsystem.components.liquidIosSheetBackground
import com.anish18.classflow.core.designsystem.components.toLiquidGlassBackdrop
import com.anish18.classflow.core.designsystem.glass.agsl.components.LiquidGlassMenu
import com.anish18.classflow.core.designsystem.glass.agsl.components.LiquidGlassMenuItem
import com.anish18.classflow.core.designsystem.glass.agsl.components.liquidMenuAnchor
import com.anish18.classflow.core.designsystem.theme.InterFontFamily
import com.anish18.classflow.core.designsystem.theme.NeonGreen
import com.anish18.classflow.core.designsystem.theme.NeonRed
import com.anish18.classflow.core.designsystem.theme.TextPrimary
import com.anish18.classflow.core.designsystem.theme.TextSecondary
import com.anish18.classflow.core.designsystem.theme.ThemeState
import com.anish18.classflow.core.designsystem.theme.WaterBlue
import kotlin.math.roundToInt

/**
 * 1:1 iOS CourseDetailView grouped card container (`CFTheme.groupedCardFill` + `CFTheme.cardBorder`, 22.dp radius, 18.dp padding).
 */
@Composable
fun CourseGroupedCard(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(18.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val isDark = ThemeState.isDark
    val shape = RoundedCornerShape(22.dp)
    val fillColor = if (isDark) Color.White.copy(alpha = 0.065f) else Color.White
    val borderColor = if (isDark) Color.White.copy(alpha = 0.09f) else Color.Black.copy(alpha = 0.07f)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(fillColor, shape)
            .border(0.8.dp, borderColor, shape)
            .padding(contentPadding),
        content = content
    )
}

/**
 * 1:1 iOS Attendance Status Card with Animated Ring, large % readout, Attended/Missed/Held metrics,
 * Goal pill opening a Liquid Glass percentage menu (60%..100% step 5%), and live Bunk Forecast banner.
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
    var draftGoal by remember(targetGoal) { mutableIntStateOf(targetGoal.coerceIn(50, 100)) }
    var showGoalMenu by remember { mutableStateOf(false) }
    var goalMenuAnchor by remember { mutableStateOf<Rect?>(null) }
    var isGoalOriginHidden by remember { mutableStateOf(false) }
    LaunchedEffect(targetGoal) {
        draftGoal = targetGoal.coerceIn(50, 100)
    }

    val forecast = remember(presentCount, totalClasses, draftGoal) {
        calculateBunkForecast(presentCount, totalClasses, draftGoal)
    }
    val isDark = ThemeState.isDark
    val iosGreen = if (isDark) Color(0xFF30D158) else Color(0xFF34C759)
    val iosRed = if (isDark) Color(0xFFFF453A) else Color(0xFFFF3B30)
    val isBelowGoal = totalClasses > 0 && attendancePct < draftGoal
    val statusTint = when {
        totalClasses == 0 -> Color(0xFF8E8E93)
        isBelowGoal -> iosRed
        else -> iosGreen
    }
    val haptic = LocalHapticFeedback.current
    val fallbackBackdrop = LocalBackdrop.current
    val goalMenuBackdrop = LocalLiquidGlassBackdrop.current
        ?: remember(fallbackBackdrop) { fallbackBackdrop.toLiquidGlassBackdrop() }
    val goalOptions = remember { listOf(60, 65, 70, 75, 80, 85, 90, 95, 100) }
    val goalMenuItemStyle = remember { TextStyle(fontSize = 15.5.sp, fontFamily = InterFontFamily) }

    CourseGroupedCard(
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Attendance Status",
                    color = TextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = InterFontFamily
                )

                Box {
                    Row(
                        modifier = Modifier
                            .liquidMenuAnchor { goalMenuAnchor = it }
                            .graphicsLayer { alpha = if (isGoalOriginHidden) 0f else 1f }
                            .clip(CircleShape)
                            .background(courseColor.copy(alpha = 0.14f))
                            .border(0.75.dp, courseColor.copy(alpha = 0.26f), CircleShape)
                            .clickable(enabled = !isGoalOriginHidden) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                showGoalMenu = true
                            }
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.TrackChanges,
                            contentDescription = null,
                            tint = courseColor,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = "Goal: $draftGoal%",
                            style = TextStyle(
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp,
                                color = courseColor,
                                fontFeatureSettings = "tnum"
                            )
                        )
                        Icon(
                            imageVector = Icons.Default.UnfoldMore,
                            contentDescription = "Change goal",
                            tint = courseColor,
                            modifier = Modifier.size(13.dp)
                        )
                    }

                    goalMenuAnchor?.let { anchor ->
                        LiquidGlassMenu(
                            expanded = showGoalMenu,
                            onDismissRequest = { showGoalMenu = false },
                            anchorBounds = anchor,
                            backdrop = goalMenuBackdrop,
                            width = 160.dp,
                            cornerRadius = 26.dp,
                            anchorSurfaceColor = courseColor.copy(alpha = 0.14f),
                            anchorBorderColor = courseColor.copy(alpha = 0.26f),
                            anchorContent = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.TrackChanges,
                                        contentDescription = null,
                                        tint = courseColor,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = "Goal: $draftGoal%",
                                        style = TextStyle(
                                            fontFamily = InterFontFamily,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 12.sp,
                                            color = courseColor,
                                            fontFeatureSettings = "tnum"
                                        )
                                    )
                                    Icon(
                                        imageVector = Icons.Default.UnfoldMore,
                                        contentDescription = null,
                                        tint = courseColor,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                            },
                            onOriginVisibilityChanged = { hidden ->
                                isGoalOriginHidden = hidden
                            },
                            onCollapseFinished = {
                                isGoalOriginHidden = false
                            }
                        ) {
                            goalOptions.forEach { pct ->
                                val isSelected = draftGoal == pct
                                LiquidGlassMenuItem(
                                    text = "$pct%",
                                    selected = isSelected,
                                    textStyle = goalMenuItemStyle,
                                    selectedColor = courseColor,
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        showGoalMenu = false
                                        draftGoal = pct
                                        onGoalChanged(pct)
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Ring + Large Hero Percentage + 3-column left-aligned metrics (1:1 CourseDetailView.swift)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                IosAttendanceRing(
                    percentage = attendancePct,
                    totalClasses = totalClasses,
                    targetGoal = draftGoal,
                    size = 76.dp,
                    strokeWidth = 7.dp,
                    accentOverride = statusTint
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "$attendancePct%",
                        style = TextStyle(
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 28.sp,
                            color = statusTint,
                            fontFeatureSettings = "tnum"
                        )
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        AttendanceMetricColumn(
                            label = "Attended",
                            value = "$presentCount",
                            tint = TextPrimary
                        )
                        AttendanceMetricColumn(
                            label = "Missed",
                            value = "$absentCount",
                            tint = iosRed
                        )
                        AttendanceMetricColumn(
                            label = "Held",
                            value = "$totalClasses",
                            tint = TextSecondary
                        )
                    }
                }
            }

            // Live Bunk Forecast Advice Banner (matching iOS borderless tinted pill)
            val bannerTint = when {
                totalClasses == 0 -> WaterBlue
                isBelowGoal -> iosRed
                else -> iosGreen
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(bannerTint.copy(alpha = 0.12f))
                    .padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (isBelowGoal) Icons.Default.Warning else Icons.Default.Verified,
                    contentDescription = null,
                    tint = bannerTint,
                    modifier = Modifier.size(21.dp)
                )
                Text(
                    text = forecast.adviceMessage,
                    color = TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    fontFamily = InterFontFamily,
                    lineHeight = 18.sp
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
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.Normal,
            fontFamily = InterFontFamily,
            color = TextSecondary
        )
        Text(
            text = value,
            style = TextStyle(
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = tint,
                fontFeatureSettings = "tnum"
            )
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
    val isDark = ThemeState.isDark
    val elevatedPillFill = if (isDark) Color.White.copy(alpha = 0.09f) else Color.Black.copy(alpha = 0.06f)
    val iosRed = if (isDark) Color(0xFFFF453A) else Color(0xFFFF3B30)
    val attachInteraction = remember { MutableInteractionSource() }
    val attachPressed by attachInteraction.collectIsPressedAsState()
    val attachScale by animateFloatAsState(
        targetValue = if (attachPressed) 0.94f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 500f),
        label = "attach_btn_scale"
    )

    CourseGroupedCard(
        modifier = modifier.fillMaxWidth()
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
                Text(
                    text = "Files & Attachments",
                    color = TextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = InterFontFamily
                )

                Row(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .graphicsLayer {
                            scaleX = attachScale
                            scaleY = attachScale
                        }
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = attachInteraction,
                            indication = null,
                            onClick = onUploadClick
                        )
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(Icons.Default.AttachFile, null, tint = courseColor, modifier = Modifier.size(16.dp))
                    Text("Attach File", color = courseColor, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, fontFamily = InterFontFamily)
                }
            }

            if (attachments.isEmpty()) {
                Text(
                    text = "Attach syllabi, handouts, or past question papers.",
                    color = TextSecondary,
                    fontSize = 13.sp,
                    fontFamily = InterFontFamily
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    attachments.forEach { attachment ->
                        key(attachment.id) {
                        val isPdf = attachment.fileType.equals("pdf", ignoreCase = true)
                        val isImage = attachment.fileType.equals("image", ignoreCase = true)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(elevatedPillFill)
                                .clickable { onOpenAttachment(attachment) }
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = when {
                                    isPdf -> Icons.Default.Description
                                    isImage -> Icons.Default.Image
                                    else -> Icons.Default.AttachFile
                                },
                                contentDescription = null,
                                tint = courseColor,
                                modifier = Modifier.size(18.dp)
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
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
                                        color = TextSecondary,
                                        fontSize = 11.sp,
                                        fontFamily = InterFontFamily
                                    )
                                }
                            }
                            if (onShareAttachmentClick != null) {
                                Box(
                                    modifier = Modifier
                                        .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                        .clip(CircleShape)
                                        .clickable { onShareAttachmentClick(attachment) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Share,
                                        contentDescription = "Share Attachment",
                                        tint = WaterBlue,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                    .clip(CircleShape)
                                    .clickable { onDeleteAttachmentClick(attachment) },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Delete,
                                    contentDescription = "Delete Attachment",
                                    tint = iosRed.copy(alpha = 0.80f),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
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
    val iosRed = if (isDark) Color(0xFFFF453A) else Color(0xFFFF3B30)
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onDeleteCourseClick),
        shape = RoundedCornerShape(16.dp),
        color = iosRed.copy(alpha = 0.12f)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp, horizontal = 16.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Outlined.Delete,
                contentDescription = null,
                tint = iosRed,
                modifier = Modifier.size(17.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Delete Course",
                color = iosRed,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = InterFontFamily
            )
        }
    }
}

@Composable
fun CourseSyllabusChecklistCard(
    topics: List<SyllabusTopic>,
    exams: List<Exam>,
    courseColor: Color,
    onAddTopicClick: () -> Unit,
    onToggleTopic: (SyllabusTopic) -> Unit,
    onLinkExam: (SyllabusTopic, String?) -> Unit,
    onDeleteTopic: (SyllabusTopic) -> Unit,
    onGenerateStudyPlan: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = ThemeState.isDark
    val elevatedFill = if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.045f)
    val iosRed = if (isDark) Color(0xFFFF453A) else Color(0xFFFF3B30)
    val completedCount = topics.count { it.isCompleted }
    val totalCount = topics.size
    val progressFraction = if (totalCount > 0) completedCount.toFloat() / totalCount.toFloat() else 0f
    val pct = (progressFraction * 100f).roundToInt()
    val examById = remember(exams) { exams.associateBy { it.id.toString() } }

    CourseGroupedCard(modifier = modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Syllabus Checklist",
                        color = TextPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = InterFontFamily
                    )
                    if (totalCount > 0) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(courseColor.copy(alpha = 0.16f))
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = "$completedCount/$totalCount • $pct%",
                                color = courseColor,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = InterFontFamily
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onAddTopicClick)
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.AddCircle,
                        contentDescription = "Add Syllabus Topic",
                        tint = courseColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Add Topic",
                        color = courseColor,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = InterFontFamily
                    )
                }
            }

            if (totalCount > 0) {
                LinearProgressIndicator(
                    progress = { progressFraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(CircleShape),
                    color = courseColor,
                    trackColor = courseColor.copy(alpha = 0.15f)
                )
            }

            if (topics.isEmpty()) {
                Text(
                    text = "Add units & topics manually, or attach a syllabus PDF or photo in Flow AI to auto-generate your checklist.",
                    color = TextSecondary,
                    fontSize = 13.sp,
                    fontFamily = InterFontFamily,
                    lineHeight = 18.sp
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    topics.forEach { topic ->
                        key(topic.id) {
                        var showExamPicker by remember(topic.id) { mutableStateOf(false) }
                        val linkedExam = topic.linkedExamId?.let { examById[it] }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(elevatedFill)
                                .padding(horizontal = 10.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                    .clip(CircleShape)
                                    .clickable { onToggleTopic(topic) },
                                contentAlignment = Alignment.Center
                            ) {
                                if (topic.isCompleted) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = "Completed",
                                        tint = NeonGreen,
                                        modifier = Modifier.size(18.dp)
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(16.dp)
                                            .border(1.5.dp, TextSecondary, CircleShape)
                                    )
                                }
                            }

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = topic.topicTitle,
                                    color = if (topic.isCompleted) TextSecondary else TextPrimary,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    fontFamily = InterFontFamily,
                                    textDecoration = if (topic.isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "${topic.unitTitle} • ${topic.estimatedMinutes}m",
                                        color = courseColor,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        fontFamily = InterFontFamily
                                    )
                                    if (exams.isNotEmpty()) {
                                        Box {
                                            Row(
                                                modifier = Modifier
                                                    .clip(CircleShape)
                                                    .background(WaterBlue.copy(alpha = 0.14f))
                                                    .clickable { showExamPicker = true }
                                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Link,
                                                    contentDescription = "Link Exam",
                                                    tint = WaterBlue,
                                                    modifier = Modifier.size(11.dp)
                                                )
                                                Text(
                                                    text = linkedExam?.title ?: "Link exam",
                                                    color = WaterBlue,
                                                    fontSize = 10.5.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            DropdownMenu(
                                                expanded = showExamPicker,
                                                onDismissRequest = { showExamPicker = false }
                                            ) {
                                                DropdownMenuItem(
                                                    text = { Text("No Linked Exam") },
                                                    onClick = {
                                                        showExamPicker = false
                                                        onLinkExam(topic, null)
                                                    }
                                                )
                                                exams.forEach { exam ->
                                                    DropdownMenuItem(
                                                        text = { Text("${exam.title} (${exam.examDate})") },
                                                        onClick = {
                                                            showExamPicker = false
                                                            onLinkExam(topic, exam.id.toString())
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                    .clip(CircleShape)
                                    .clickable { onDeleteTopic(topic) },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Delete,
                                    contentDescription = "Delete Topic",
                                    tint = iosRed.copy(alpha = 0.80f),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        }
                    }
                }

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(onClick = onGenerateStudyPlan),
                    shape = RoundedCornerShape(14.dp),
                    color = courseColor.copy(alpha = 0.16f)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 11.dp, horizontal = 14.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = courseColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(7.dp))
                        Text(
                            text = "Generate Revision Schedule",
                            color = courseColor,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = InterFontFamily
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AddSyllabusTopicDialog(
    visible: Boolean,
    exams: List<Exam>,
    onDismiss: () -> Unit,
    onSave: (unitTitle: String, topicTitle: String, linkedExamId: String?, estimatedMinutes: Int) -> Unit
) {
    var unitTitle by remember { mutableStateOf("Unit 1") }
    var topicTitle by remember { mutableStateOf("") }
    var selectedExamId by remember { mutableStateOf<String?>(exams.firstOrNull()?.id?.toString()) }
    var estimatedMinutes by remember { mutableIntStateOf(45) }
    var examMenuExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(visible) {
        if (visible) {
            unitTitle = "Unit 1"
            topicTitle = ""
            selectedExamId = exams.firstOrNull()?.id?.toString()
            estimatedMinutes = 45
            examMenuExpanded = false
        }
    }

    val canSave = topicTitle.trim().isNotEmpty()

    LiquidDialog(
        visible = visible,
        title = null,
        onDismissRequest = onDismiss,
        dialogHeight = 460.dp,
        cornerRadius = 32.dp,
        avoidNavBar = true,
        showDragHandle = true,
        containerColor = liquidIosSheetBackground(),
        solidContainer = true
    ) {
        val dismissDialog = LocalLiquidDialogDismiss.current
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
        ) {
            LiquidSheetTopBar(
                title = "Add Syllabus Topic",
                onCancel = dismissDialog,
                onConfirm = {
                    if (canSave) {
                        onSave(unitTitle.trim().ifBlank { "Unit 1" }, topicTitle.trim(), selectedExamId, estimatedMinutes)
                        dismissDialog()
                    }
                },
                canConfirm = canSave
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                LiquidFormSection(header = "Topic Details") {
                    LiquidFormTextRow(
                        value = unitTitle,
                        onValueChange = { unitTitle = it },
                        placeholder = "Unit / Module (e.g. Unit 1)"
                    )
                    LiquidFormDivider()
                    LiquidFormTextRow(
                        value = topicTitle,
                        onValueChange = { topicTitle = it },
                        placeholder = "Topic Title"
                    )
                }

                LiquidFormSection(header = "Estimated Revision Time") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        listOf(30, 45, 60, 90).forEach { mins ->
                            val active = estimatedMinutes == mins
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 42.dp)
                                    .clip(CircleShape)
                                    .clickable { estimatedMinutes = mins },
                                shape = CircleShape,
                                color = if (active) WaterBlue else WaterBlue.copy(alpha = 0.14f)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "${mins}m",
                                        color = if (active) Color.White else WaterBlue,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        fontFamily = InterFontFamily
                                    )
                                }
                            }
                        }
                    }
                }

                if (exams.isNotEmpty()) {
                    val selectedName = exams.firstOrNull { it.id.toString() == selectedExamId }?.title ?: "None"
                    LiquidFormSection(header = "Linked Exam") {
                        Box(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clickable { examMenuExpanded = true }
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Exam Link",
                                    color = TextPrimary,
                                    fontSize = 15.sp,
                                    fontFamily = InterFontFamily
                                )
                                Text(
                                    text = selectedName,
                                    color = WaterBlue,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFamily = InterFontFamily,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            DropdownMenu(
                                expanded = examMenuExpanded,
                                onDismissRequest = { examMenuExpanded = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("None") },
                                    onClick = { selectedExamId = null; examMenuExpanded = false }
                                )
                                exams.forEach { exam ->
                                    DropdownMenuItem(
                                        text = { Text("${exam.title} (${exam.examDate})") },
                                        onClick = { selectedExamId = exam.id.toString(); examMenuExpanded = false }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
