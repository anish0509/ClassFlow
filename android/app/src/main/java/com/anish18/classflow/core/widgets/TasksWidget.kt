package com.anish18.classflow.core.widgets

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.*
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.anish18.classflow.MainActivity
import com.anish18.classflow.R
import com.anish18.classflow.core.data.database.TimetableDatabase
import com.anish18.classflow.core.data.model.Task
import com.anish18.classflow.features.navigation.Screen
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

val TaskIdKey = ActionParameters.Key<String>("task_id_key")
private val DestinationKey = ActionParameters.Key<String>("destination")

class TasksWidget : GlanceAppWidget() {

    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val db = TimetableDatabase.getInstance(context)

        var pendingTasks = emptyList<Task>()
        var coursesShortNameMap = emptyMap<String, String>()
        var courseColorMap = emptyMap<String, String>()

        try {
            val allPending = db.taskDao().getPendingTasks()
            val activeSemester = db.semesterDao().getActiveSemester()
            val activeCourseIds = if (activeSemester != null) {
                val courses = db.courseDao().getCoursesBySemester(activeSemester.id)
                coursesShortNameMap = courses.associate {
                    it.id to if (it.shortName.isNotBlank()) it.shortName else it.name.take(6)
                }
                courseColorMap = courses.associate { it.id to it.color }
                courses.map { it.id }.toSet()
            } else {
                emptySet()
            }
            pendingTasks = allPending
                .filter { it.courseId == null || it.courseId in activeCourseIds }
                .sortedWith(
                    compareBy<Task>(
                        { it.dueDate.isNullOrBlank() },
                        { it.dueDate?.trim() ?: "" },
                        { it.dueTime?.trim().orEmpty() },
                        { it.title }
                    )
                )
        } catch (e: Exception) {
            e.printStackTrace()
        }

        provideContent {
            GlanceTheme {
                TasksWidgetContent(
                    context = context,
                    pendingTasks = pendingTasks,
                    coursesShortNameMap = coursesShortNameMap,
                    courseColorMap = courseColorMap
                )
            }
        }
    }

    @Composable
    private fun TasksWidgetContent(
        context: Context,
        pendingTasks: List<Task>,
        coursesShortNameMap: Map<String, String>,
        courseColorMap: Map<String, String>
    ) {
        val size = LocalSize.current
        val width = size.width
        val height = size.height

        val isNarrow = width < 185.dp
        val isShort = height < 130.dp
        val isCompact = isNarrow || isShort
        val isMedium = !isCompact && height < 245.dp

        val cornerDp = remember {
            resolveSystemWidgetCornerDp(context)
        }

        val textPrimary = WidgetColors.textPrimary
        val textSecondary = WidgetColors.textSecondary
        val textMuted = WidgetColors.textMuted
        val purpleTint = WidgetColors.purpleTint
        val greenTint = WidgetColors.greenTint
        val orangeTint = WidgetColors.orangeTint
        val redTint = WidgetColors.redTint

        val today = LocalDate.now()
        val overdueCount = pendingTasks.count { task ->
            !task.dueDate.isNullOrBlank() && try {
                LocalDate.parse(task.dueDate.trim()).isBefore(today)
            } catch (_: Exception) {
                false
            }
        }

        val accentPalette = listOf(
            Color(0xFFBF5AF2),
            Color(0xFF32ADE6),
            Color(0xFF30D158),
            Color(0xFFFF9F0A),
            Color(0xFFFF375F)
        )

        val openTasksAction = actionStartActivity<MainActivity>(
            actionParametersOf(DestinationKey to Screen.Home.route)
        )

        val horizPad = if (isCompact) 11.dp else 14.dp
        val vertPad = if (isCompact) 10.dp else 12.dp
        val headerBottomPad = when {
            isCompact -> 5.dp
            isMedium -> 5.5.dp
            else -> 8.dp
        }
        val rowBottomSpacing = when {
            isCompact -> 4.dp
            isMedium -> 4.5.dp
            else -> 5.5.dp
        }

        Box(
            modifier = GlanceModifier
                .fillMaxSize()
                .appWidgetBackground()
                .cornerRadius(cornerDp.dp)
                .background(ImageProvider(R.drawable.widget_glass_tasks_bg))
        ) {
            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .padding(horizontal = horizPad, vertical = vertPad)
            ) {
                // Header Row
                Row(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .padding(bottom = headerBottomPad)
                        .clickable(openTasksAction),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = GlanceModifier
                            .size(if (isCompact || isMedium) 20.dp else 21.dp)
                            .cornerRadius(11.dp)
                            .background(ImageProvider(R.drawable.widget_header_icon_purple_bg)),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            provider = ImageProvider(R.drawable.ic_widget_tasks),
                            contentDescription = null,
                            modifier = GlanceModifier.size(11.5.dp)
                        )
                    }
                    Spacer(modifier = GlanceModifier.width(6.dp))

                    Column(modifier = GlanceModifier.defaultWeight()) {
                        Text(
                            text = if (isNarrow) "TASKS" else "Pending Tasks",
                            style = TextStyle(
                                color = if (isNarrow) textSecondary else textPrimary,
                                fontSize = if (isNarrow) 10.5.sp else 13.5.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1
                        )
                        if (!isCompact && !isNarrow && overdueCount > 0) {
                            Text(
                                text = "$overdueCount overdue",
                                style = TextStyle(
                                    color = redTint,
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                maxLines = 1
                            )
                        }
                    }

                    Box(
                        modifier = GlanceModifier
                            .cornerRadius(12.dp)
                            .background(ImageProvider(R.drawable.widget_pill_glass))
                            .padding(horizontal = if (isNarrow) 7.dp else 8.5.dp, vertical = 3.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (pendingTasks.isNotEmpty()) {
                                if (isNarrow) "${pendingTasks.size}" else "${pendingTasks.size} pending"
                            } else {
                                "Clear"
                            },
                            style = TextStyle(
                                color = if (pendingTasks.isEmpty()) greenTint else purpleTint,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1
                        )
                    }
                }

                if (pendingTasks.isEmpty()) {
                    Box(
                        modifier = GlanceModifier
                            .fillMaxSize()
                            .cornerRadius(15.dp)
                            .background(ImageProvider(R.drawable.widget_row_glass))
                            .clickable(openTasksAction)
                            .padding(12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Image(
                                provider = ImageProvider(R.drawable.ic_widget_check_seal),
                                contentDescription = null,
                                modifier = GlanceModifier.size(20.dp)
                            )
                            Spacer(modifier = GlanceModifier.width(9.dp))
                            Column {
                                Text(
                                    text = "All Caught Up!",
                                    style = TextStyle(
                                        color = textPrimary,
                                        fontSize = if (isCompact) 12.5.sp else 13.5.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    maxLines = 1
                                )
                                Text(
                                    text = if (isShort) "No pending tasks" else "All tasks completed! You're caught up.",
                                    style = TextStyle(
                                        color = textSecondary,
                                        fontSize = 11.sp
                                    ),
                                    maxLines = 2
                                )
                            }
                        }
                    }
                } else {
                    LazyColumn(modifier = GlanceModifier.fillMaxWidth().defaultWeight()) {
                        items(pendingTasks) { task ->
                            val shortCourseName = task.courseId?.let { coursesShortNameMap[it] }
                            val hexColor = task.courseId?.let { courseColorMap[it] }
                            val stripeColor = parseHexColor(
                                hexColor,
                                accentPalette[pendingTasks.indexOf(task) % accentPalette.size]
                            )

                            Box(
                                modifier = GlanceModifier
                                    .fillMaxWidth()
                                    .padding(bottom = rowBottomSpacing)
                            ) {
                                TaskRow(
                                    task = task,
                                    shortCourseName = shortCourseName,
                                    stripeColor = stripeColor,
                                    textPrimary = textPrimary,
                                    textMuted = textMuted,
                                    purpleTint = purpleTint,
                                    orangeTint = orangeTint,
                                    redTint = redTint,
                                    isNarrow = isNarrow,
                                    isCompact = isCompact,
                                    isMedium = isMedium,
                                    openTasksAction = openTasksAction
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun TaskRow(
        task: Task,
        shortCourseName: String?,
        stripeColor: Color,
        textPrimary: ColorProvider,
        textMuted: ColorProvider,
        purpleTint: ColorProvider,
        orangeTint: ColorProvider,
        redTint: ColorProvider,
        isNarrow: Boolean,
        isCompact: Boolean,
        isMedium: Boolean,
        openTasksAction: androidx.glance.action.Action
    ) {
        val completeAction = actionRunCallback<ToggleTaskAction>(
            actionParametersOf(TaskIdKey to task.id)
        )

        val today = LocalDate.now()
        val isOverdue = !task.dueDate.isNullOrBlank() && try {
            LocalDate.parse(task.dueDate.trim()).isBefore(today)
        } catch (_: Exception) {
            false
        }

        val priorityLower = task.priority.lowercase()
        val priorityColor = when (priorityLower) {
            "high" -> Color(0xFFFF3B30)
            "low" -> Color(0xFF34C759)
            else -> Color(0xFFFF9F0A)
        }

        val formattedDue = formatDueDate(task.dueDate, task.dueTime, isOverdue)

        val rowVertPad = when {
            isCompact -> 4.5.dp
            isMedium -> 5.dp
            else -> 7.dp
        }
        val stripeH = if (isCompact || isMedium) 22.dp else 26.dp

        Row(
            modifier = GlanceModifier
                .fillMaxWidth()
                .cornerRadius(15.dp)
                .background(ImageProvider(R.drawable.widget_row_glass))
                .padding(horizontal = 9.dp, vertical = rowVertPad),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = GlanceModifier
                    .width(3.dp)
                    .height(stripeH)
                    .cornerRadius(2.dp)
                    .background(if (isOverdue) Color(0xFFFF453A) else stripeColor)
            ) {}

            Spacer(modifier = GlanceModifier.width(7.dp))

            // 1-Tap Priority Status Ring
            Box(
                modifier = GlanceModifier
                    .size(20.dp)
                    .cornerRadius(10.dp)
                    .background(priorityColor.copy(alpha = 0.22f))
                    .clickable(completeAction),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "✓",
                    style = TextStyle(
                        color = ColorProvider(priorityColor),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
            }

            Spacer(modifier = GlanceModifier.width(8.dp))

            Column(
                modifier = GlanceModifier
                    .defaultWeight()
                    .clickable(openTasksAction)
            ) {
                Text(
                    text = task.title,
                    style = TextStyle(
                        color = textPrimary,
                        fontSize = if (isCompact) 11.5.sp else 12.5.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1
                )

                val metaText = buildString {
                    if (!shortCourseName.isNullOrBlank()) append(shortCourseName)
                    if (formattedDue != null) {
                        if (isNotEmpty()) append(" • ")
                        append(formattedDue)
                    }
                }
                if (metaText.isNotEmpty()) {
                    val dueTextColor = when {
                        isOverdue -> redTint
                        formattedDue?.startsWith("Today", ignoreCase = true) == true -> orangeTint
                        else -> textMuted
                    }
                    Text(
                        text = metaText,
                        style = TextStyle(
                            color = dueTextColor,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        maxLines = 1
                    )
                }
            }

            if (!isNarrow) {
                Spacer(modifier = GlanceModifier.width(6.dp))
                Box(
                    modifier = GlanceModifier
                        .cornerRadius(10.dp)
                        .background(ImageProvider(R.drawable.widget_pill_glass))
                        .padding(horizontal = 6.5.dp, vertical = 2.5.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = priorityLower.uppercase(),
                        style = TextStyle(
                            color = if (priorityLower == "high") orangeTint else purpleTint,
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1
                    )
                }
            }
        }
    }

    private fun formatDueDate(dueDateStr: String?, dueTimeStr: String?, isOverdue: Boolean): String? {
        if (dueDateStr.isNullOrBlank() && dueTimeStr.isNullOrBlank()) return null

        val dateText = if (!dueDateStr.isNullOrBlank()) {
            try {
                val date = LocalDate.parse(dueDateStr.trim())
                val today = LocalDate.now()
                when {
                    date.isEqual(today) -> "Today"
                    date.isEqual(today.plusDays(1)) -> "Tomorrow"
                    date.isEqual(today.minusDays(1)) -> "Yesterday"
                    date.year == today.year -> date.format(DateTimeFormatter.ofPattern("MMM d", Locale.US))
                    else -> date.format(DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US))
                }
            } catch (_: Exception) {
                dueDateStr
            }
        } else null

        val timeText = if (!dueTimeStr.isNullOrBlank()) {
            try {
                val parts = dueTimeStr.trim().split(":")
                val hour = parts[0].toInt()
                val minute = parts.getOrNull(1)?.filter { it.isDigit() }?.toIntOrNull() ?: 0
                String.format(Locale.US, "%02d:%02d", hour, minute)
            } catch (_: Exception) {
                dueTimeStr
            }
        } else null

        val combined = when {
            dateText != null && timeText != null -> "$dateText • $timeText"
            dateText != null -> dateText
            timeText != null -> timeText
            else -> null
        } ?: return null

        return if (isOverdue) "Overdue • $combined" else combined
    }

    private fun parseHexColor(hex: String?, fallback: Color): Color {
        if (hex.isNullOrBlank()) return fallback
        return try {
            val cleanHex = hex.removePrefix("#")
            val colorInt = when (cleanHex.length) {
                6 -> (0xFF000000 or cleanHex.toLong(16)).toInt()
                8 -> cleanHex.toLong(16).toInt()
                else -> return fallback
            }
            Color(colorInt)
        } catch (_: Exception) {
            fallback
        }
    }
}

class ToggleTaskAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val taskId = parameters[TaskIdKey] ?: return
        val db = TimetableDatabase.getInstance(context)

        try {
            val taskDao = db.taskDao()
            val task = taskDao.getTaskById(taskId)
            if (task != null) {
                taskDao.updateTask(
                    task.copy(
                        status = "completed",
                        completedAt = Instant.now().toString()
                    )
                )
                TasksWidget().update(context, glanceId)
                TasksWidget().updateAll(context)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}
