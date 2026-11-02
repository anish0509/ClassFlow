package com.anish18.classflow.core.designsystem.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anish18.classflow.core.data.model.ClassSession
import com.anish18.classflow.core.data.model.Course
import com.anish18.classflow.core.data.model.Holiday
import com.anish18.classflow.core.data.model.Task
import com.anish18.classflow.core.data.model.isActiveOnDate
import com.anish18.classflow.core.designsystem.theme.InterFontFamily
import com.anish18.classflow.core.designsystem.theme.NeonOrange
import com.anish18.classflow.core.designsystem.theme.TextMuted
import com.anish18.classflow.core.designsystem.theme.TextPrimary
import com.anish18.classflow.core.designsystem.theme.TextSecondary
import com.anish18.classflow.core.designsystem.theme.ThemeState
import com.anish18.classflow.core.designsystem.theme.WaterBlue
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Live iOS 26/27 Liquid Glass Preview Card for Classes & Schedule Home Widget.
 */
@Composable
fun ClassesWidgetPreviewCard(
    classes: List<ClassSession>,
    courses: List<Course>,
    holidays: List<Holiday>,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val isDark = ThemeState.isDark
    val today = remember { LocalDate.now() }
    val todayStr = today.toString()
    val holiday = remember(holidays, todayStr) { holidays.find { it.date == todayStr } }
    val todayClasses = remember(classes, today, compact) {
        classes.filter { it.isActiveOnDate(today) }.sortedBy { it.startTime }.take(if (compact) 2 else 3)
    }

    val bgBrush = if (isDark) {
        Brush.linearGradient(
            listOf(Color(0xFF1A2232).copy(alpha = 0.92f), Color(0xFF14161D).copy(alpha = 0.96f))
        )
    } else {
        Brush.linearGradient(
            listOf(Color.White.copy(alpha = 0.95f), Color(0xFFF0F4FA).copy(alpha = 0.95f))
        )
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = Color.Transparent,
        border = BorderStroke(
            0.8.dp,
            Brush.verticalGradient(
                listOf(
                    Color.White.copy(alpha = if (isDark) 0.24f else 0.90f),
                    WaterBlue.copy(alpha = if (isDark) 0.14f else 0.12f)
                )
            )
        ),
        shadowElevation = if (isDark) 4.dp else 6.dp
    ) {
        Column(
            modifier = Modifier
                .background(bgBrush)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = WaterBlue.copy(alpha = 0.18f)
                    ) {
                        Box(modifier = Modifier.padding(5.dp)) {
                            Icon(
                                imageVector = Icons.Default.CalendarToday,
                                contentDescription = null,
                                tint = WaterBlue,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                    Text(
                        text = today.format(DateTimeFormatter.ofPattern("EEE, d MMM", Locale.US)),
                        color = TextPrimary,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = InterFontFamily
                    )
                }

                Surface(
                    shape = CircleShape,
                    color = WaterBlue.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = if (holiday?.isAcademic == true) "HOLIDAY" else "${todayClasses.size} CLASSES",
                        color = if (holiday?.isAcademic == true) NeonOrange else WaterBlue,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = InterFontFamily,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            if (holiday?.isAcademic == true) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(NeonOrange.copy(alpha = 0.12f), RoundedCornerShape(14.dp))
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Default.WbSunny, null, tint = NeonOrange, modifier = Modifier.size(20.dp))
                    Column {
                        Text(holiday.reason, color = TextPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                        Text("Academic holiday • No lectures today", color = TextSecondary, fontSize = 11.5.sp)
                    }
                }
            } else if (todayClasses.isEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(if (isDark) Color.White.copy(alpha = 0.05f) else Color.Black.copy(alpha = 0.03f), RoundedCornerShape(14.dp))
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Default.CheckCircle, null, tint = Color(0xFF34C759), modifier = Modifier.size(18.dp))
                    Text("No classes scheduled for today", color = TextSecondary, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
                }
            } else {
                todayClasses.forEach { session ->
                    val course = courses.find { it.id == session.courseId }
                    val cColor = parseHexColorSafe(course?.color, WaterBlue)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (isDark) Color.White.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.035f))
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .width(3.5.dp)
                                .height(26.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(cColor)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = format24HourTime(session.startTime),
                            style = TextStyle(
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = TextPrimary,
                                fontFeatureSettings = "tnum"
                            ),
                            modifier = Modifier.width(44.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (compact) (course?.shortName?.takeIf { it.isNotBlank() } ?: course?.name ?: "Class") else (course?.name ?: "Class"),
                                color = TextPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val room = session.room?.takeIf { it.isNotBlank() } ?: course?.room
                            if (!compact && !room.isNullOrBlank()) {
                                Text(room, color = TextMuted, fontSize = 10.5.sp, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Live iOS 26/27 Liquid Glass Preview Card for Tasks & Deadlines Home Widget.
 */
@Composable
fun TasksWidgetPreviewCard(
    tasks: List<Task>,
    courses: List<Course>,
    modifier: Modifier = Modifier
) {
    val isDark = ThemeState.isDark
    val pendingTasks = remember(tasks) {
        tasks.filter { !it.status.equals("completed", ignoreCase = true) }.take(3)
    }

    val purpleAccent = Color(0xFFBF5AF2)
    val bgBrush = if (isDark) {
        Brush.linearGradient(
            listOf(Color(0xFF231834).copy(alpha = 0.92f), Color(0xFF14161D).copy(alpha = 0.96f))
        )
    } else {
        Brush.linearGradient(
            listOf(Color.White.copy(alpha = 0.95f), Color(0xFFF5F0FA).copy(alpha = 0.95f))
        )
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = Color.Transparent,
        border = BorderStroke(
            0.8.dp,
            Brush.verticalGradient(
                listOf(
                    Color.White.copy(alpha = if (isDark) 0.24f else 0.90f),
                    purpleAccent.copy(alpha = if (isDark) 0.24f else 0.18f)
                )
            )
        ),
        shadowElevation = if (isDark) 4.dp else 6.dp
    ) {
        Column(
            modifier = Modifier
                .background(bgBrush)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = purpleAccent.copy(alpha = 0.18f)
                    ) {
                        Box(modifier = Modifier.padding(5.dp)) {
                            Icon(
                                imageVector = Icons.Default.Checklist,
                                contentDescription = null,
                                tint = purpleAccent,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                    Text(
                        text = "Tasks & Deadlines",
                        color = TextPrimary,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = InterFontFamily
                    )
                }

                Surface(
                    shape = CircleShape,
                    color = purpleAccent.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = "${pendingTasks.size} PENDING",
                        color = purpleAccent,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = InterFontFamily,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            if (pendingTasks.isEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(if (isDark) Color.White.copy(alpha = 0.05f) else Color.Black.copy(alpha = 0.03f), RoundedCornerShape(14.dp))
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Default.CheckCircle, null, tint = Color(0xFF34C759), modifier = Modifier.size(18.dp))
                    Text("All caught up! Zero pending tasks.", color = TextSecondary, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
                }
            } else {
                pendingTasks.forEach { task ->
                    val course = courses.find { it.id == task.courseId }
                    val isOverdue = !task.dueDate.isNullOrBlank() && try {
                        LocalDate.parse(task.dueDate.trim()).isBefore(LocalDate.now())
                    } catch (_: Exception) {
                        false
                    }
                    val priTint = when {
                        isOverdue -> Color(0xFFFF3B30)
                        task.priority.equals("high", ignoreCase = true) -> Color(0xFFFF3B30)
                        task.priority.equals("low", ignoreCase = true) -> Color(0xFF34C759)
                        else -> NeonOrange
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (isDark) Color.White.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.035f))
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.RadioButtonUnchecked,
                            contentDescription = null,
                            tint = priTint,
                            modifier = Modifier.size(16.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = task.title,
                                color = TextPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val sub = listOfNotNull(course?.shortName, task.dueDate).joinToString(" • ")
                            if (sub.isNotBlank()) {
                                Text(sub, color = TextMuted, fontSize = 10.5.sp, maxLines = 1)
                            }
                        }
                        Surface(
                            shape = CircleShape,
                            color = priTint.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = task.priority.uppercase(),
                                color = priTint,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
