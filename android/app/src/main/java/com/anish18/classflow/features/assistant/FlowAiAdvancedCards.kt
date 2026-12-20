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




@Composable
internal fun WhatIfCardView(card: ActionCard.WhatIfCard) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("🔮", fontSize = 16.sp)
                Text(
                    text = "What-If Simulator",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(
                        if (card.isSafeOverall) Color(0xFF30D158).copy(alpha = 0.18f)
                        else Color(0xFFFF453A).copy(alpha = 0.18f)
                    )
                    .border(
                        0.5.dp,
                        if (card.isSafeOverall) Color(0xFF30D158).copy(alpha = 0.5f)
                        else Color(0xFFFF453A).copy(alpha = 0.5f),
                        RoundedCornerShape(8.dp)
                    )
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    text = if (card.isSafeOverall) "SAFE TO BUNK" else "AT RISK",
                    color = if (card.isSafeOverall) Color(0xFF30D158) else Color(0xFFFF453A),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Text(
            text = "Scenario: \"${card.scenario}\"",
            style = MaterialTheme.typography.bodySmall.copy(
                color = TextSecondary,
                fontSize = 11.sp
            )
        )

        // Recommendation Box
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(
                    if (card.isSafeOverall) Color(0xFF30D158).copy(alpha = 0.10f)
                    else Color(0xFFFF453A).copy(alpha = 0.12f)
                )
                .border(
                    0.5.dp,
                    if (card.isSafeOverall) Color(0xFF30D158).copy(alpha = 0.35f)
                    else Color(0xFFFF453A).copy(alpha = 0.35f),
                    RoundedCornerShape(10.dp)
                )
                .padding(10.dp)
        ) {
            Text(
                text = card.recommendation,
                style = MaterialTheme.typography.bodySmall.copy(
                    color = TextPrimary,
                    fontWeight = FontWeight.Medium,
                    lineHeight = 16.sp
                )
            )
        }

        // Affected courses list
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            card.rows.forEach { row ->
                val courseColor = runCatching { Color(android.graphics.Color.parseColor(row.courseColor)) }.getOrDefault(Color(0xFF0A84FF))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(FrostedGlass)
                        .border(0.5.dp, FrostedGlassBorder, RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(courseColor)
                        )
                        Column {
                            Text(
                                text = row.courseName,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    color = TextPrimary
                                ),
                                maxLines = 1
                            )
                            Text(
                                text = "Current ${row.currentPct.toInt()}%  →  Projected ${row.projectedPct.toInt()}% (Target: ${row.targetPct}%)",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = TextSecondary,
                                    fontSize = 10.sp
                                )
                            )
                        }
                    }

                    val deltaText = "%+.1f%%".format(row.deltaPct)
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(
                                if (row.isAtRisk) Color(0xFFFF453A).copy(alpha = 0.18f)
                                else Color(0xFF8B5CF6).copy(alpha = 0.18f)
                            )
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = deltaText,
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = if (row.isAtRisk) Color(0xFFFF453A) else Color(0xFFC084FC),
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun CancelledGapCardView(
    card: ActionCard.CancelledGapCard,
    cardActions: FlowAiCardActions
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("⚡", fontSize = 16.sp)
                Text(
                    text = "Class Cancelled",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFFFF9F0A).copy(alpha = 0.18f))
                    .border(0.5.dp, Color(0xFFFF9F0A).copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    text = "${card.durationMinutes}m Free Window",
                    color = Color(0xFFFF9F0A),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Text(
            text = "\"${card.courseName}\" session (${card.openedSlot}) was cancelled today. Attendance marked with zero penalty.",
            style = MaterialTheme.typography.bodySmall.copy(
                color = TextSecondary,
                fontSize = 12.sp,
                lineHeight = 16.sp
            )
        )

        if (!card.suggestedTaskTitle.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF0A84FF).copy(alpha = 0.12f))
                    .border(0.5.dp, Color(0xFF0A84FF).copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                    .padding(10.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "💡 Auto Gap Study Suggestion",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = Color(0xFF64D2FF),
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp
                        )
                    )
                    Text(
                        text = "Use this ${card.durationMinutes}-minute window to complete:\n\"${card.suggestedTaskTitle}\"",
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = TextPrimary,
                            fontWeight = FontWeight.Medium
                        )
                    )
                    card.suggestedTaskId?.let { tid ->
                        Spacer(modifier = Modifier.height(4.dp))
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(NeonGreen.copy(alpha = 0.16f))
                                .border(0.6.dp, NeonGreen.copy(alpha = 0.5f), CircleShape)
                                .iosSpringClickable(targetScale = 0.92f) {
                                    cardActions.onCompleteTask(tid)
                                }
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "Mark Task Done",
                                color = NeonGreen,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun SwapClassesCardView(
    card: ActionCard.SwapClassesCard,
    cardActions: FlowAiCardActions
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("🔁", fontSize = 16.sp)
                Text(
                    text = "Timetable Slot Swapped",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                )
            }
            if (card.canUndo) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(WaterBlue.copy(alpha = 0.14f))
                        .border(0.7.dp, WaterBlue.copy(alpha = 0.45f), CircleShape)
                        .iosSpringClickable(targetScale = 0.90f) { cardActions.onUndoAction() }
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text("Undo", color = WaterBlue, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(FrostedGlass)
                    .border(0.5.dp, FrostedGlassBorder, RoundedCornerShape(10.dp))
                    .padding(8.dp)
            ) {
                Column {
                    Text(card.course1, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold, color = TextPrimary), maxLines = 1)
                    Text("Now: ${card.slot1}", style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary, fontSize = 10.sp))
                }
            }

            Text("⇄", fontSize = 18.sp, color = Color(0xFF8B5CF6), fontWeight = FontWeight.Bold)

            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(FrostedGlass)
                    .border(0.5.dp, FrostedGlassBorder, RoundedCornerShape(10.dp))
                    .padding(8.dp)
            ) {
                Column {
                    Text(card.course2, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold, color = TextPrimary), maxLines = 1)
                    Text("Now: ${card.slot2}", style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary, fontSize = 10.sp))
                }
            }
        }

        Text(
            text = "Timetable updated. Tap Undo anytime to restore original slots.",
            style = MaterialTheme.typography.labelSmall.copy(color = TextMuted, fontSize = 10.sp)
        )
    }
}

@Composable
internal fun HolidayRangeCardView(
    card: ActionCard.HolidayRangeCard,
    cardActions: FlowAiCardActions
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("🌴", fontSize = 16.sp)
                Text(
                    text = card.reason,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF30D158).copy(alpha = 0.18f))
                        .border(0.5.dp, Color(0xFF30D158).copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "${card.daysCount} Days Off",
                        color = Color(0xFF30D158),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                if (card.canUndo) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(WaterBlue.copy(alpha = 0.14f))
                            .border(0.7.dp, WaterBlue.copy(alpha = 0.45f), CircleShape)
                            .iosSpringClickable(targetScale = 0.90f) { cardActions.onUndoAction() }
                            .padding(horizontal = 9.dp, vertical = 3.dp)
                    ) {
                        Text("Undo", color = WaterBlue, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        Text(
            text = buildMarkdownAnnotatedString("Dates: ${card.dateRange}\n• **${card.mutedClassesCount} classes muted** across this period with zero attendance penalties."),
            style = MaterialTheme.typography.bodySmall.copy(
                color = TextSecondary,
                fontSize = 12.sp,
                lineHeight = 16.sp
            )
        )
    }
}

@Composable
internal fun HolidaysCardView(
    card: ActionCard.HolidaysCard,
    cardActions: FlowAiCardActions
) {
    if (card.holidays.isEmpty()) {
        Text("No holidays marked yet.", style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary))
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "ACADEMIC HOLIDAYS",
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.ExtraBold,
                color = TextPrimary,
                fontSize = 11.sp,
                letterSpacing = 0.8.sp
            )
        )
        card.holidays.forEach { holiday ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.White.copy(alpha = 0.04f))
                    .border(0.5.dp, FrostedGlassBorder, RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = holiday.reason,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold, color = TextPrimary)
                    )
                    Text(
                        text = holiday.date,
                        style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary)
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(NeonPink.copy(alpha = 0.14f))
                        .border(0.6.dp, NeonPink.copy(alpha = 0.45f), CircleShape)
                        .iosSpringClickable(targetScale = 0.90f) {
                            cardActions.onRemoveHoliday(holiday.id)
                        }
                        .padding(horizontal = 9.dp, vertical = 4.dp)
                ) {
                    Text("Remove", color = NeonPink, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AppScopeCardView(card: ActionCard.AppScopeCard) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("🛡️", fontSize = 16.sp)
                Text(
                    text = "ClassFlow Domain Only",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFF6C63FF).copy(alpha = 0.18f))
                    .border(0.5.dp, Color(0xFF6C63FF).copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    text = "ACADEMIC SCOPE",
                    color = Color(0xFF6C63FF),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Text(
            text = "Flow AI is strictly tailored for your college academic life. Here are the core areas I handle:",
            style = MaterialTheme.typography.bodySmall.copy(
                color = TextSecondary,
                fontSize = 11.sp,
                lineHeight = 15.sp
            )
        )

        // Allowed categories grid
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            card.allowedCategories.forEach { category ->
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.White.copy(alpha = 0.04f))
                        .border(0.5.dp, FrostedGlassBorder, RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = category,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = TextPrimary,
                            fontWeight = FontWeight.Medium,
                            fontSize = 11.sp
                        )
                    )
                }
            }
        }

        if (card.suggestedPrompts.isNotEmpty()) {
            Text(
                text = "Try asking:",
                style = MaterialTheme.typography.labelSmall.copy(
                    color = TextMuted,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 10.sp
                )
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                card.suggestedPrompts.forEach { prompt ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("•", color = NeonBlue, fontSize = 12.sp)
                        Text(
                            text = "\"$prompt\"",
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = TextPrimary,
                                fontSize = 12.sp,
                                fontStyle = androidx.compose.ui.text.font.FontStyle.Italic
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun AppGuidanceCardView(
    card: ActionCard.AppGuidanceCard,
    cardActions: FlowAiCardActions
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("💡", fontSize = 16.sp)
                Text(
                    text = card.feature,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                )
            }
            if (card.targetTab != null) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color(0xFF30D158).copy(alpha = 0.18f))
                        .border(0.6.dp, Color(0xFF30D158).copy(alpha = 0.5f), CircleShape)
                        .iosSpringClickable(targetScale = 0.90f) {
                            cardActions.onNavigateToTab(card.targetTab)
                        }
                        .padding(horizontal = 9.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "Open ${card.targetTab.replaceFirstChar { it.uppercase() }} ↗",
                        color = Color(0xFF30D158),
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Description box
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(Color.White.copy(alpha = 0.04f))
                .border(0.5.dp, FrostedGlassBorder, RoundedCornerShape(10.dp))
                .padding(10.dp)
        ) {
            Text(
                text = card.description,
                style = MaterialTheme.typography.bodySmall.copy(
                    color = TextPrimary,
                    fontSize = 12.sp,
                    lineHeight = 16.sp
                )
            )
        }

        // Step by step list
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            card.steps.forEach { step ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Text("✓", color = Color(0xFF30D158), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text(
                        text = step,
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = TextSecondary,
                            fontSize = 12.sp,
                            lineHeight = 16.sp
                        )
                    )
                }
            }
        }
    }
}

// ── Advanced Action Card Views ──────────────────────────────────────────────

@Composable
internal fun ExamReadinessCardView(
    card: ActionCard.ExamReadinessCard,
    cardActions: FlowAiCardActions
) {
    val isDark = ThemeState.isDark
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "EXAM READINESS",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.ExtraBold,
                    color = TextPrimary,
                    fontSize = 11.sp,
                    letterSpacing = 0.8.sp
                )
            )
            Text(
                text = "${card.items.size} course${if (card.items.size == 1) "" else "s"}",
                style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary, fontSize = 11.sp)
            )
        }

        if (card.items.isEmpty()) {
            Text(card.summary, style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary))
            return
        }

        card.items.forEach { item ->
            val accent = runCatching {
                Color(android.graphics.Color.parseColor(item.courseColor))
            }.getOrDefault(WaterBlue)
            val scoreColor = when {
                item.readinessScore >= 80 -> NeonGreen
                item.readinessScore >= 55 -> NeonOrange
                else -> NeonPink
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.White.copy(alpha = if (isDark) 0.04f else 0.55f))
                    .border(0.6.dp, FrostedGlassBorder, RoundedCornerShape(12.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(accent)
                        )
                        Column {
                            Text(
                                text = item.courseName,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold, color = TextPrimary),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            item.examTitle?.let { ex ->
                                val dayTag = item.daysUntil?.let { if (it == 0) "Today" else "in ${it}d" } ?: item.examDate.orEmpty()
                                Text(
                                    text = "$ex • $dayTag",
                                    style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary, fontSize = 11.sp)
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(scoreColor.copy(alpha = 0.16f))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = "${item.readinessScore}%",
                            color = scoreColor,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // Readiness Progress Bar
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(CircleShape)
                        .background(TextSecondary.copy(alpha = 0.18f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth((item.readinessScore / 100f).coerceIn(0.04f, 1f))
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(scoreColor)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val syllabusText = if (item.totalTopics > 0) {
                        "${item.completedTopics}/${item.totalTopics} topics · ${item.statusLabel}"
                    } else item.statusLabel
                    Text(
                        text = syllabusText,
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary, fontSize = 11.sp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    if (item.totalTopics > item.completedTopics && item.scheduledRevisionCount == 0) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(WaterBlue.copy(alpha = 0.15f))
                                .border(0.6.dp, WaterBlue.copy(alpha = 0.45f), CircleShape)
                                .iosSpringClickable(targetScale = 0.92f) {
                                    cardActions.onGenerateRevisionPlan(item.courseName, item.examTitle)
                                }
                                .padding(horizontal = 9.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "Plan Revision",
                                color = WaterBlue,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun WeeklyAuditCardView(card: ActionCard.WeeklyAuditCard) {
    val isDark = ThemeState.isDark
    val maxMins = (card.days.maxOfOrNull { it.totalMinutes } ?: 60).coerceAtLeast(60)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "WEEKLY WORKLOAD AUDIT",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.ExtraBold,
                    color = TextPrimary,
                    fontSize = 11.sp,
                    letterSpacing = 0.8.sp
                )
            )
            Text(
                text = "${"%.1f".format(card.totalHours)} hrs / wk",
                style = MaterialTheme.typography.labelSmall.copy(
                    color = WaterBlue,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.5.sp
                )
            )
        }

        // Compact 7-day bar chart
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 84.dp)
                .padding(top = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            card.days.forEach { d ->
                val ratio = (d.totalMinutes.toFloat() / maxMins.toFloat()).coerceIn(0f, 1f)
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom
                ) {
                    Text(
                        text = if (d.classCount > 0) "${d.classCount}" else "·",
                        fontSize = 10.sp,
                        color = if (d.classCount > 0) TextSecondary else TextMuted
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Box(
                        modifier = Modifier
                            .width(14.dp)
                            .height((42f * ratio).dp.coerceAtLeast(4.dp))
                            .clip(RoundedCornerShape(5.dp))
                            .background(
                                if (d.totalMinutes > 0) WaterBlue
                                else TextSecondary.copy(alpha = if (isDark) 0.16f else 0.12f)
                            )
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = d.dayName,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TextSecondary
                    )
                }
            }
        }

        if (card.clashes.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(NeonPink.copy(alpha = 0.12f))
                    .border(0.6.dp, NeonPink.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                    .padding(9.dp)
            ) {
                Text(
                    text = "⚠️ ${card.clashes.joinToString("\n")}",
                    style = MaterialTheme.typography.labelSmall.copy(color = NeonPink, fontWeight = FontWeight.Medium)
                )
            }
        } else {
            Text(
                text = "✅ Zero schedule clashes" + (card.bestStudyWindow?.let { " · Deep focus gap: $it" } ?: ""),
                style = MaterialTheme.typography.labelSmall.copy(color = NeonGreen, fontWeight = FontWeight.SemiBold)
            )
        }
    }
}

@Composable
internal fun SyllabusStatusCardView(
    card: ActionCard.SyllabusStatusCard,
    cardActions: FlowAiCardActions
) {
    val isDark = ThemeState.isDark
    val accent = runCatching {
        Color(android.graphics.Color.parseColor(card.courseColor))
    }.getOrDefault(WaterBlue)

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = card.courseName.uppercase(),
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.ExtraBold,
                    color = TextPrimary,
                    fontSize = 11.sp,
                    letterSpacing = 0.8.sp
                )
            )
            Text(
                text = "${card.completedCount}/${card.totalCount} done",
                style = MaterialTheme.typography.labelSmall.copy(
                    color = accent,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp
                )
            )
        }

        if (card.topics.isEmpty()) {
            Text(
                "No syllabus topics saved yet. Attach a PDF or photo of your syllabus!",
                style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary)
            )
            return
        }

        card.topics.take(8).forEach { topic ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.White.copy(alpha = if (isDark) 0.04f else 0.55f))
                    .iosSpringClickable(targetScale = 0.97f) {
                        cardActions.onToggleSyllabusTopic(topic.id)
                    }
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(if (topic.isCompleted) NeonGreen else Color.Transparent)
                        .border(1.4.dp, if (topic.isCompleted) NeonGreen else TextSecondary, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    if (topic.isCompleted) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(11.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = topic.topicTitle,
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = if (topic.isCompleted) TextSecondary else TextPrimary,
                            fontWeight = FontWeight.Medium,
                            textDecoration = if (topic.isCompleted) TextDecoration.LineThrough else TextDecoration.None
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${topic.unitTitle} · ${topic.estimatedMinutes}m",
                        style = MaterialTheme.typography.labelSmall.copy(color = TextMuted, fontSize = 10.5.sp)
                    )
                }
            }
        }
    }
}

