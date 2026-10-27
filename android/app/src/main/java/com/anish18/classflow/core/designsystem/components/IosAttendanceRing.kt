package com.anish18.classflow.core.designsystem.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anish18.classflow.core.designsystem.theme.InterFontFamily
import com.anish18.classflow.core.designsystem.theme.TextPrimary
import com.anish18.classflow.core.designsystem.theme.ThemeState
import kotlin.math.roundToInt

/**
 * 1:1 iOS AttendanceRing mirror (`AttendanceRing.swift` + `ClassesView.swift`):
 * - Subtle inner tinted glass backing circle
 * - Smooth spring sweep animation (0 -> target%) & appear scale (0.88f -> 1f)
 * - Soft glowing active progress arc + rotated angular sweep starting cleanly at 12 o'clock
 * - Synchronized tabular integer percentage readout (`0%` when totalClasses == 0)
 */
@Composable
fun IosAttendanceRing(
    percentage: Int,
    totalClasses: Int,
    targetGoal: Int = 75,
    modifier: Modifier = Modifier,
    size: Dp = 58.dp,
    strokeWidth: Dp = 5.5.dp,
    accentOverride: Color? = null
) {
    val safePercent = percentage.coerceIn(0, 100)
    val targetProgress = if (totalClasses > 0) (safePercent / 100f).coerceIn(0f, 1f) else 0f

    val animatedProgress = remember { Animatable(0f) }
    val appearScale = remember { Animatable(0.88f) }

    LaunchedEffect(targetProgress, safePercent) {
        appearScale.animateTo(
            targetValue = 1f,
            animationSpec = spring(dampingRatio = 0.72f, stiffness = 360f)
        )
    }
    LaunchedEffect(targetProgress) {
        animatedProgress.animateTo(
            targetValue = targetProgress,
            animationSpec = spring(dampingRatio = 0.72f, stiffness = 220f)
        )
    }

    val isDark = ThemeState.isDark
    val ringColor = accentOverride ?: when {
        totalClasses == 0 -> Color(0xFF8E8E93)
        safePercent >= targetGoal -> Color(0xFF33D17A)
        safePercent >= (targetGoal - 15).coerceAtLeast(0) -> Color(0xFFFF9E29)
        else -> Color(0xFFF26B6B)
    }

    val trackColor = ringColor.copy(alpha = if (isDark) 0.18f else 0.15f)
    val strokePx = with(LocalDensity.current) { strokeWidth.toPx() }
    val sweepFraction = animatedProgress.value.coerceIn(0f, 1f)
    val displayNumber = if (totalClasses == 0) "0%" else "${(sweepFraction * 100f).roundToInt().coerceIn(0, 100)}%"

    val numberFontSize = remember(size) {
        when {
            size >= 72.dp -> 18.sp
            size >= 56.dp -> 14.sp
            else -> 12.sp
        }
    }

    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = appearScale.value
                scaleY = appearScale.value
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val inset = strokePx / 2f
            val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)
            val topLeft = Offset(inset, inset)
            val center = Offset(this.size.width / 2f, this.size.height / 2f)

            // Subtle inner glass backing (matching AttendanceRing.swift:51-53)
            drawCircle(
                color = ringColor.copy(alpha = if (isDark) 0.08f else 0.06f),
                radius = (this.size.minDimension / 2f) - strokePx * 0.55f,
                center = center
            )

            // Track ring
            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )

            // Active progress sweep with soft glow
            if (sweepFraction > 0.005f) {
                val sweepDeg = 360f * sweepFraction
                withTransform({
                    rotate(degrees = -90f, pivot = center)
                }) {
                    // Soft optical halo under arc
                    drawArc(
                        color = ringColor.copy(alpha = if (isDark) 0.30f else 0.18f),
                        startAngle = 0f,
                        sweepAngle = sweepDeg,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokePx * 1.45f, cap = StrokeCap.Round)
                    )

                    val brush = Brush.sweepGradient(
                        0.0f to ringColor.copy(alpha = 0.75f),
                        0.72f to ringColor,
                        1.0f to ringColor.copy(alpha = 0.95f),
                        center = center
                    )
                    drawArc(
                        brush = brush,
                        startAngle = 0f,
                        sweepAngle = sweepDeg,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                    )
                }
            }
        }

        Text(
            text = displayNumber,
            style = TextStyle(
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = numberFontSize,
                color = if (totalClasses == 0) TextPrimary.copy(alpha = 0.55f) else TextPrimary,
                fontFeatureSettings = "tnum"
            )
        )
    }
}
