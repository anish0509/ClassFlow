package com.anish18.classflow.core.designsystem.components

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.appwidget.updateAll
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
import com.anish18.classflow.core.widgets.ClassesWidget
import com.anish18.classflow.core.widgets.ClassesWidgetReceiver
import com.anish18.classflow.core.widgets.TasksWidget
import com.anish18.classflow.core.widgets.TasksWidgetReceiver
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val WidgetDateFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE, d MMM", Locale.US)

suspend fun triggerAllWidgetsRefresh(context: Context) {
    withContext(Dispatchers.IO) {
        try {
            ClassesWidget().updateAll(context)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {}
        try {
            TasksWidget().updateAll(context)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {}
        try {
            val mgr = AppWidgetManager.getInstance(context)
            val clsIds = mgr.getAppWidgetIds(ComponentName(context, ClassesWidgetReceiver::class.java))
            if (clsIds.isNotEmpty()) {
                context.sendBroadcast(
                    Intent(AppWidgetManager.ACTION_APPWIDGET_UPDATE).apply {
                        component = ComponentName(context, ClassesWidgetReceiver::class.java)
                        putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, clsIds)
                    }
                )
            }
            val tskIds = mgr.getAppWidgetIds(ComponentName(context, TasksWidgetReceiver::class.java))
            if (tskIds.isNotEmpty()) {
                context.sendBroadcast(
                    Intent(AppWidgetManager.ACTION_APPWIDGET_UPDATE).apply {
                        component = ComponentName(context, TasksWidgetReceiver::class.java)
                        putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, tskIds)
                    }
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {}
    }
}

@Composable
private fun TransparentWidgetPreviewCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val isDark = ThemeState.isDark
    val cardShape = RoundedCornerShape(24.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(
                if (isDark) Color.White.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.04f)
            )
            .border(
                width = 0.75.dp,
                color = if (isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.08f),
                shape = cardShape
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            content = content
        )
    }
}

/**
 * Simple transparent preview card for the Today's Classes home widget.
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

    val rowFill = if (isDark) Color.White.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.04f)

    TransparentWidgetPreviewCard(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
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
                Column {
                    Text(
                        text = "Today's Classes",
                        color = TextPrimary,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = InterFontFamily
                    )
                    Text(
                        text = today.format(WidgetDateFormatter),
                        color = TextMuted,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                        fontFamily = InterFontFamily
                    )
                }
            }

            Surface(
                shape = CircleShape,
                color = if (isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.06f)
            ) {
                Text(
                    text = if (holiday?.isAcademic == true) "Holiday" else "${todayClasses.size} Classes",
                    color = if (holiday?.isAcademic == true) NeonOrange else WaterBlue,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = InterFontFamily,
                    modifier = Modifier.padding(horizontal = 8.5.dp, vertical = 3.dp)
                )
            }
        }

        if (holiday?.isAcademic == true) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(NeonOrange.copy(alpha = 0.12f))
                    .padding(11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Default.WbSunny, null, tint = NeonOrange, modifier = Modifier.size(20.dp))
                Column {
                    Text(holiday.reason, color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Text("Academic holiday • No lectures today", color = TextSecondary, fontSize = 11.sp)
                }
            }
        } else if (todayClasses.isEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(rowFill)
                    .padding(11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Default.CheckCircle, null, tint = Color(0xFF34C759), modifier = Modifier.size(18.dp))
                Text("No classes scheduled for today", color = TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            }
        } else {
            todayClasses.forEach { session ->
                val course = courses.find { it.id == session.courseId }
                val cColor = parseHexColorSafe(course?.color, WaterBlue)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(rowFill)
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = format24HourTime(session.startTime),
                        style = TextStyle(
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.5.sp,
                            color = TextPrimary,
                            fontFeatureSettings = "tnum"
                        ),
                        modifier = Modifier.width(40.dp)
                    )
                    Box(
                        modifier = Modifier
                            .width(3.dp)
                            .height(22.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(cColor)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (compact) (course?.shortName?.takeIf { it.isNotBlank() } ?: course?.name ?: "Class") else (course?.name ?: "Class"),
                            color = TextPrimary,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val room = session.room?.takeIf { it.isNotBlank() } ?: course?.room
                        if (!compact && !room.isNullOrBlank()) {
                            Text(room, color = TextMuted, fontSize = 10.sp, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Simple transparent preview card for the Pending Tasks home widget.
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
    val rowFill = if (isDark) Color.White.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.04f)

    TransparentWidgetPreviewCard(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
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
                    text = "Pending Tasks",
                    color = TextPrimary,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = InterFontFamily
                )
            }

            Surface(
                shape = CircleShape,
                color = if (isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.06f)
            ) {
                Text(
                    text = "${pendingTasks.size} pending",
                    color = purpleAccent,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = InterFontFamily,
                    modifier = Modifier.padding(horizontal = 8.5.dp, vertical = 3.dp)
                )
            }
        }

        if (pendingTasks.isEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(rowFill)
                    .padding(11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Default.CheckCircle, null, tint = Color(0xFF34C759), modifier = Modifier.size(18.dp))
                Text("All caught up! Zero pending tasks.", color = TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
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
                        .background(rowFill)
                        .padding(horizontal = 10.dp, vertical = 7.dp),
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
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val sub = listOfNotNull(course?.shortName, task.dueDate).joinToString(" • ")
                        if (sub.isNotBlank()) {
                            Text(sub, color = TextMuted, fontSize = 10.sp, maxLines = 1)
                        }
                    }
                    Surface(
                        shape = CircleShape,
                        color = priTint.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = task.priority.uppercase(),
                            color = priTint,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }
    }
}
