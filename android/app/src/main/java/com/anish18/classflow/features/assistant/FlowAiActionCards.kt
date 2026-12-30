package com.anish18.classflow.features.assistant

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.ImageDecoder
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import android.graphics.BitmapFactory
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick as semanticOnClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.adamglin.PhosphorIcons
import com.adamglin.phosphoricons.Fill
import com.adamglin.phosphoricons.Regular
import com.adamglin.phosphoricons.fill.*
import com.adamglin.phosphoricons.regular.*
import com.anish18.classflow.core.ai.*
import com.anish18.classflow.core.data.model.AttendanceStatus
import com.anish18.classflow.core.designsystem.components.LocalBackdrop
import com.anish18.classflow.core.designsystem.components.LocalLiquidGlassBackdrop
import com.anish18.classflow.core.designsystem.components.liquidGlassButtonInput
import com.anish18.classflow.core.designsystem.components.rememberLiquidGlassButtonMotion
import com.anish18.classflow.core.designsystem.components.toLiquidGlassBackdrop
import com.anish18.classflow.core.designsystem.glass.agsl.LiquidGlass
import com.anish18.classflow.core.designsystem.glass.agsl.drawLiquidGlass
import com.anish18.classflow.core.designsystem.glass.agsl.effects.applyIos27FloatingChromeGlass
import com.anish18.classflow.core.designsystem.glass.agsl.effects.ios27FallbackSpecular
import com.anish18.classflow.core.designsystem.glass.agsl.effects.ios27FallbackSurfaceColor
import com.anish18.classflow.core.designsystem.glass.agsl.effects.ios27FloatingChromeDepthShadow
import com.anish18.classflow.core.designsystem.glass.agsl.shapes.LiquidCapsule
import com.anish18.classflow.core.designsystem.theme.*
import com.anish18.classflow.features.settings.GeminiSettingsDialog
import kotlinx.coroutines.launch
import java.util.*



// ── Action Card Views (Apple Siri Widgets) ───────────────────────────────────

@Composable
internal fun ActionCardView(
    card: ActionCard,
    retryQuery: String?,
    cardActions: FlowAiCardActions
) {
    val isDark = ThemeState.isDark
    val borderBrush = Brush.verticalGradient(
        listOf(
            Color.White.copy(alpha = if (isDark) 0.18f else 0.65f),
            Color.White.copy(alpha = if (isDark) 0.05f else 0.18f)
        )
    )

    // Single luminous frosted Apple Siri Widget panel
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 12.dp,
                shape = RoundedCornerShape(22.dp),
                spotColor = Color.Black.copy(alpha = if (isDark) 0.35f else 0.08f),
                ambientColor = Color.Black.copy(alpha = if (isDark) 0.18f else 0.04f)
            )
            .clip(RoundedCornerShape(22.dp))
            .background(
                if (isDark) Color.White.copy(alpha = 0.06f)
                else Color.White.copy(alpha = 0.84f)
            )
            .border(1.dp, borderBrush, RoundedCornerShape(22.dp))
            .padding(16.dp)
    ) {
        // Specular top highlight shelf
        Box(
            modifier = Modifier
                .matchParentSize()
                .clip(RoundedCornerShape(22.dp))
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.White.copy(alpha = if (isDark) 0.10f else 0.30f),
                        0.25f to Color.Transparent
                    )
                )
        )

        when (card) {
            is ActionCard.TodayScheduleCard -> TodayScheduleCardView(card, cardActions)
            is ActionCard.AttendanceCard -> AttendanceCardView(card)
            is ActionCard.TasksCard -> TasksCardView(card, cardActions)
            is ActionCard.ExamsCard -> ExamsCardView(card, cardActions)
            is ActionCard.FreeTimeCard -> FreeTimeCardView(card)
            is ActionCard.StatsCard -> StatsCardView(card)
            is ActionCard.ConfirmationCard -> ConfirmationCardView(card, cardActions)
            is ActionCard.PendingConfirmationCard -> PendingConfirmationCardView(card, cardActions)
            is ActionCard.ErrorCard -> ErrorCardView(card, retryQuery, cardActions)
            is ActionCard.WhatIfCard -> WhatIfCardView(card)
            is ActionCard.CancelledGapCard -> CancelledGapCardView(card, cardActions)
            is ActionCard.SwapClassesCard -> SwapClassesCardView(card, cardActions)
            is ActionCard.HolidayRangeCard -> HolidayRangeCardView(card, cardActions)
            is ActionCard.HolidaysCard -> HolidaysCardView(card, cardActions)
            is ActionCard.AppScopeCard -> AppScopeCardView(card)
            is ActionCard.AppGuidanceCard -> AppGuidanceCardView(card, cardActions)
            is ActionCard.ExamReadinessCard -> ExamReadinessCardView(card, cardActions)
            is ActionCard.WeeklyAuditCard -> WeeklyAuditCardView(card)
            is ActionCard.SyllabusStatusCard -> SyllabusStatusCardView(card, cardActions)
        }
    }
}

@Composable
private fun TodayScheduleCardView(
    card: ActionCard.TodayScheduleCard,
    cardActions: FlowAiCardActions
) {
    val holidayReason = card.holidayReason
    if (holidayReason != null) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("🌴", fontSize = 20.sp)
            Column {
                Text(
                    text = "${card.dateLabel} • Academic Holiday",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold, color = NeonGreen)
                )
                Text(
                    text = holidayReason,
                    style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary)
                )
            }
        }
        return
    }
    if (card.entries.isEmpty()) {
        Text(
            "No classes scheduled",
            style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary)
        )
        return
    }

    val isDark = ThemeState.isDark
    val infiniteTransition = rememberInfiniteTransition(label = "schedule_pulse")
    val livePulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "live_pulse_alpha"
    )

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Widget Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = PhosphorIcons.Regular.CalendarBlank,
                    contentDescription = null,
                    tint = TextPrimary,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = card.dateLabel.uppercase(),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.ExtraBold,
                        color = TextPrimary,
                        fontSize = 11.sp,
                        letterSpacing = 0.8.sp
                    )
                )
            }
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = if (isDark) 0.08f else 0.40f))
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            ) {
                Text(
                    text = "${card.entries.size} session${if (card.entries.size > 1) "s" else ""}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = TextSecondary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 10.5.sp
                    )
                )
            }
        }

        // Clean borderless session items (NO NESTED BOXES!)
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            card.entries.forEachIndexed { index, entry ->
                val entryColor = runCatching {
                    Color(android.graphics.Color.parseColor(entry.courseColor))
                }.getOrDefault(if (isDark) Color.White else Color.Black)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Glowing vertical course accent capsule
                    Box(
                        modifier = Modifier
                            .width(4.dp)
                            .height(38.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(entryColor)
                    )

                    // Course info
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = entry.courseName,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                color = when {
                                    entry.isCancelled -> TextSecondary.copy(alpha = 0.5f)
                                    entry.isPast -> TextSecondary
                                    else -> TextPrimary
                                },
                                fontSize = 14.5.sp,
                                textDecoration = if (entry.isCancelled) TextDecoration.LineThrough else TextDecoration.None
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "${entry.startTime} – ${entry.endTime}" +
                                   (entry.room?.let { " · Room $it" } ?: ""),
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = TextSecondary.copy(alpha = if (entry.isCancelled || entry.isPast) 0.5f else 0.85f),
                                fontSize = 12.sp
                            )
                        )
                    }

                    // Live / Cancelled status + 1-tap attendance action pills on the right
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (entry.isCancelled) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(NeonOrange.copy(alpha = 0.16f))
                                    .border(0.5.dp, NeonOrange.copy(alpha = 0.4f), CircleShape)
                                    .padding(horizontal = 7.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "CANCELLED",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = NeonOrange,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 9.sp
                                    )
                                )
                            }
                        } else if (entry.isOngoing) {
                            Row(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(NeonGreen.copy(alpha = 0.16f))
                                    .border(0.5.dp, NeonGreen.copy(alpha = livePulseAlpha), CircleShape)
                                    .padding(horizontal = 7.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(5.dp)
                                        .clip(CircleShape)
                                        .background(NeonGreen.copy(alpha = livePulseAlpha))
                                )
                                Text(
                                    text = "LIVE",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = NeonGreen,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 9.sp,
                                        letterSpacing = 0.5.sp
                                    )
                                )
                            }
                        }

                        if (!entry.isCancelled && entry.classId != null && entry.courseId != null && entry.dateStr != null) {
                            val isPresent = AttendanceStatus.isAttended(entry.attendanceStatus)
                            val isAbsent = AttendanceStatus.isAbsent(entry.attendanceStatus)
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isPresent) NeonGreen.copy(alpha = 0.22f)
                                        else Color.White.copy(alpha = if (isDark) 0.08f else 0.55f)
                                    )
                                    .border(
                                        0.7.dp,
                                        if (isPresent) NeonGreen else FrostedGlassBorder,
                                        CircleShape
                                    )
                                    .iosSpringClickable(targetScale = 0.88f) {
                                        cardActions.onMarkSessionAttendance(
                                            entry.classId,
                                            entry.courseId,
                                            entry.dateStr,
                                            AttendanceStatus.PRESENT.value
                                        )
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "Mark Present",
                                    tint = if (isPresent) NeonGreen else TextSecondary,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isAbsent) NeonPink.copy(alpha = 0.22f)
                                        else Color.White.copy(alpha = if (isDark) 0.08f else 0.55f)
                                    )
                                    .border(
                                        0.7.dp,
                                        if (isAbsent) NeonPink else FrostedGlassBorder,
                                        CircleShape
                                    )
                                    .iosSpringClickable(targetScale = 0.88f) {
                                        cardActions.onMarkSessionAttendance(
                                            entry.classId,
                                            entry.courseId,
                                            entry.dateStr,
                                            AttendanceStatus.ABSENT.value
                                        )
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Mark Absent",
                                    tint = if (isAbsent) NeonPink else TextSecondary,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                    }
                }

                if (index < card.entries.size - 1) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp)
                            .height(0.5.dp)
                            .background(Color.White.copy(alpha = if (isDark) 0.06f else 0.20f))
                    )
                }
            }
        }
    }
}
@Composable
private fun AttendanceCardView(card: ActionCard.AttendanceCard) {
    if (card.rows.isEmpty()) {
        Text(
            "No attendance data recorded yet.",
            style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary)
        )
        return
    }

    val isDark = ThemeState.isDark

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Widget Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = PhosphorIcons.Regular.ChartPieSlice,
                    contentDescription = null,
                    tint = TextPrimary,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = "ATTENDANCE OVERVIEW",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.ExtraBold,
                        color = TextPrimary,
                        fontSize = 11.sp,
                        letterSpacing = 0.8.sp
                    )
                )
            }
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = if (isDark) 0.08f else 0.40f))
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            ) {
                Text(
                    text = "${card.rows.size} courses",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = TextSecondary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 10.5.sp
                    )
                )
            }
        }

        // Clean borderless course rows (NO NESTED BOXES!)
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            card.rows.forEachIndexed { index, row ->
                val minPct = row.minRequired?.toFloat() ?: 75f
                val pct = row.percentage
                val isLow = pct < minPct
                val isSafe = pct >= minPct + 10f

                val statusColor = when {
                    isLow -> Color(0xFFE53935)
                    isSafe -> Color(0xFF34C759)
                    else -> Color(0xFFFB8C00)
                }

                val courseColor = runCatching {
                    Color(android.graphics.Color.parseColor(row.courseColor))
                }.getOrDefault(if (isDark) Color.White else Color.Black)

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    // Header: Course name + Percentage badge
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(4.dp)
                                    .height(28.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(courseColor)
                            )
                            Column {
                                Text(
                                    text = row.courseName,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        color = TextPrimary,
                                        fontSize = 14.sp
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${row.attended}/${row.total} attended · P:${row.presents} A:${row.absents}",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = TextSecondary,
                                        fontSize = 10.5.sp
                                    )
                                )
                            }
                        }

                        // Percentage Badge
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(statusColor.copy(alpha = 0.15f))
                                .border(0.6.dp, statusColor.copy(alpha = 0.35f), CircleShape)
                                .padding(horizontal = 9.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "${pct.toInt()}%",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = statusColor,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 11.sp
                                )
                            )
                        }
                    }

                    // Progress Bar
                    LinearProgressIndicator(
                        progress = { (pct / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp)
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp)),
                        color = statusColor,
                        trackColor = Color.White.copy(alpha = if (isDark) 0.08f else 0.20f)
                    )

                    // Smart Bunk / Catch-up advice
                    val adviceText = when {
                        row.total == 0 -> "No sessions recorded yet."
                        row.skipCount > 0 -> "🟢 Safe to bunk up to ${row.skipCount} class${if (row.skipCount > 1) "es" else ""}!"
                        row.attendNeeded > 0 -> "🔴 Need to attend ${row.attendNeeded} consecutive class${if (row.attendNeeded > 1) "es" else ""} for ${row.minRequired ?: 75}%!"
                        else -> "🟢 Exactly on track at ${pct.toInt()}% (target ${row.minRequired ?: 75}%)."
                    }

                    Text(
                        text = adviceText,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = if (row.attendNeeded > 0) Color(0xFFE53935) else Color(0xFF34C759),
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 10.5.sp
                        ),
                        modifier = Modifier.padding(start = 14.dp)
                    )
                }

                if (index < card.rows.size - 1) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp)
                            .height(0.5.dp)
                            .background(Color.White.copy(alpha = if (isDark) 0.06f else 0.20f))
                    )
                }
            }
        }
    }
}
