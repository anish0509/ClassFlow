package com.anish18.classflow.core.designsystem.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anish18.classflow.core.data.model.Course
import com.anish18.classflow.core.designsystem.theme.InterFontFamily
import com.anish18.classflow.core.designsystem.theme.TextPrimary
import com.anish18.classflow.core.designsystem.theme.TextSecondary
import kotlin.math.ceil
import kotlin.math.floor

// MARK: - Bunk Forecast Math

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
