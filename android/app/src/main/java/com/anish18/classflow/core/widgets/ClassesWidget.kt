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
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.*
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.anish18.classflow.MainActivity
import com.anish18.classflow.R
import com.anish18.classflow.core.data.database.TimetableDatabase
import com.anish18.classflow.core.data.model.AttendanceStatus
import com.anish18.classflow.core.data.model.ClassSession
import com.anish18.classflow.core.data.model.Holiday
import com.anish18.classflow.core.data.model.isActiveOnDate
import com.anish18.classflow.features.navigation.Screen
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val DestinationKey = ActionParameters.Key<String>("destination")

class ClassesWidget : GlanceAppWidget() {

    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val db = TimetableDatabase.getInstance(context)

        var todayClasses = emptyList<ClassSession>()
        var coursesMap = emptyMap<String, String>()
        var courseShortMap = emptyMap<String, String>()
        var courseColorMap = emptyMap<String, String>()
        var attendanceMap = emptyMap<String, String>()
        var todayHoliday: Holiday? = null

        try {
            val today = LocalDate.now()
            val todayDateStr = today.toString()
            todayHoliday = db.holidayDao().getHolidaysByDate(todayDateStr).firstOrNull()

            val activeSemester = db.semesterDao().getActiveSemester()
            if (activeSemester != null) {
                val courses = db.courseDao().getCoursesBySemester(activeSemester.id)
                coursesMap = courses.associate { it.id to it.name }
                courseShortMap = courses.associate { it.id to it.shortName }
                courseColorMap = courses.associate { it.id to it.color }

                val withinSemester = todayDateStr >= activeSemester.startDate && todayDateStr <= activeSemester.endDate
                if (withinSemester) {
                    todayClasses = db.classSessionDao().getClassesBySemester(activeSemester.id)
                        .filter { it.isActiveOnDate(today) }
                        .sortedBy { it.startTime }

                    val attMap = mutableMapOf<String, String>()
                    for (session in todayClasses) {
                        val record = db.attendanceDao().getAttendanceForClassAndDate(session.id, todayDateStr)
                        if (record != null) {
                            attMap[session.id] = record.status
                        }
                    }
                    attendanceMap = attMap
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        provideContent {
            GlanceTheme {
                ClassesWidgetContent(
                    context = context,
                    todayClasses = todayClasses,
                    coursesMap = coursesMap,
                    courseShortMap = courseShortMap,
                    courseColorMap = courseColorMap,
                    attendanceMap = attendanceMap,
                    todayHoliday = todayHoliday
                )
            }
        }
    }

    @Composable
    private fun ClassesWidgetContent(
        context: Context,
        todayClasses: List<ClassSession>,
        coursesMap: Map<String, String>,
        courseShortMap: Map<String, String>,
        courseColorMap: Map<String, String>,
        attendanceMap: Map<String, String>,
        todayHoliday: Holiday?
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

        val textPrimary = ColorProvider(R.color.widget_text_primary)
        val textSecondary = ColorProvider(R.color.widget_text_secondary)
        val textMuted = ColorProvider(R.color.widget_text_muted)
        val cyanTint = ColorProvider(R.color.widget_cyan_tint)
        val greenTint = ColorProvider(R.color.widget_green_tint)

        val accentPalette = listOf(
            Color(0xFF32ADE6),
            Color(0xFFBF5AF2),
            Color(0xFFFF375F),
            Color(0xFF30D158),
            Color(0xFFFF9F0A)
        )

        val openHomeAction = actionStartActivity<MainActivity>(
            actionParametersOf(DestinationKey to Screen.Home.route)
        )

        val todayDateFormatted = rememberTodayFormatted()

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
                .background(ImageProvider(R.drawable.widget_glass_classes_bg))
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
                        .clickable(openHomeAction),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = GlanceModifier
                            .size(if (isCompact || isMedium) 20.dp else 21.dp)
                            .cornerRadius(11.dp)
                            .background(ImageProvider(R.drawable.widget_header_icon_cyan_bg)),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            provider = ImageProvider(R.drawable.ic_widget_calendar),
                            contentDescription = null,
                            modifier = GlanceModifier.size(11.5.dp)
                        )
                    }
                    Spacer(modifier = GlanceModifier.width(6.dp))

                    Column(modifier = GlanceModifier.defaultWeight()) {
                        Text(
                            text = if (isNarrow) "CLASSES" else "Today's Classes",
                            style = TextStyle(
                                color = if (isNarrow) textSecondary else textPrimary,
                                fontSize = if (isNarrow) 10.5.sp else 13.5.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1
                        )
                        if (!isCompact && !isNarrow) {
                            Text(
                                text = todayDateFormatted,
                                style = TextStyle(
                                    color = textMuted,
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                maxLines = 1
                            )
                        }
                    }

                    val markedCount = attendanceMap.size
                    val totalCount = todayClasses.size
                    val isAllMarked = markedCount == totalCount && totalCount > 0

                    Box(
                        modifier = GlanceModifier
                            .cornerRadius(12.dp)
                            .background(ImageProvider(R.drawable.widget_pill_glass))
                            .padding(horizontal = if (isNarrow) 7.dp else 8.5.dp, vertical = 3.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        val statusText = when {
                            todayHoliday?.isAcademic == true -> "Holiday"
                            totalCount > 0 && isNarrow -> "$totalCount"
                            totalCount > 0 && markedCount > 0 -> "$markedCount/$totalCount done"
                            totalCount > 0 -> "$totalCount Classes"
                            else -> "Free"
                        }
                        val badgeColor = when {
                            todayHoliday?.isAcademic == true || isAllMarked -> greenTint
                            else -> cyanTint
                        }
                        Text(
                            text = statusText,
                            style = TextStyle(
                                color = badgeColor,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1
                        )
                    }
                }

                if (todayHoliday?.isAcademic == true) {
                    Box(
                        modifier = GlanceModifier
                            .fillMaxSize()
                            .cornerRadius(15.dp)
                            .background(ImageProvider(R.drawable.widget_row_glass))
                            .clickable(openHomeAction)
                            .padding(12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Image(
                                provider = ImageProvider(R.drawable.ic_widget_sun),
                                contentDescription = null,
                                modifier = GlanceModifier.size(20.dp)
                            )
                            Spacer(modifier = GlanceModifier.width(9.dp))
                            Column {
                                Text(
                                    text = "Academic Holiday",
                                    style = TextStyle(
                                        color = greenTint,
                                        fontSize = if (isCompact) 13.sp else 14.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    maxLines = 1
                                )
                                Text(
                                    text = todayHoliday.reason.ifBlank { "No classes scheduled today." },
                                    style = TextStyle(
                                        color = textSecondary,
                                        fontSize = 11.sp
                                    ),
                                    maxLines = 2
                                )
                            }
                        }
                    }
                } else if (todayClasses.isEmpty()) {
                    Box(
                        modifier = GlanceModifier
                            .fillMaxSize()
                            .cornerRadius(15.dp)
                            .background(ImageProvider(R.drawable.widget_row_glass))
                            .clickable(openHomeAction)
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
                                    text = if (isNarrow) "Free Day" else "All Clear Today",
                                    style = TextStyle(
                                        color = textPrimary,
                                        fontSize = if (isCompact) 12.5.sp else 13.5.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    maxLines = 1
                                )
                                Text(
                                    text = "No classes scheduled today.",
                                    style = TextStyle(
                                        color = textSecondary,
                                        fontSize = 11.sp
                                    ),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                } else {
                    LazyColumn(modifier = GlanceModifier.fillMaxWidth().defaultWeight()) {
                        items(todayClasses) { session ->
                            val subjectName = coursesMap[session.courseId] ?: "Class Session"
                            val courseCode = courseShortMap[session.courseId]
                            val hexColor = courseColorMap[session.courseId]
                            val stripeColor = parseHexColor(
                                hexColor,
                                accentPalette[todayClasses.indexOf(session) % accentPalette.size]
                            )
                            val attendanceStatus = attendanceMap[session.id]

                            Box(
                                modifier = GlanceModifier
                                    .fillMaxWidth()
                                    .padding(bottom = rowBottomSpacing)
                            ) {
                                ClassRow(
                                    session = session,
                                    subjectName = subjectName,
                                    courseCode = courseCode,
                                    attendanceStatus = attendanceStatus,
                                    stripeColor = stripeColor,
                                    textPrimary = textPrimary,
                                    textSecondary = textSecondary,
                                    textMuted = textMuted,
                                    cyanTint = cyanTint,
                                    greenTint = greenTint,
                                    isNarrow = isNarrow,
                                    isCompact = isCompact,
                                    isMedium = isMedium,
                                    openHomeAction = openHomeAction
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun ClassRow(
        session: ClassSession,
        subjectName: String,
        courseCode: String?,
        attendanceStatus: String?,
        stripeColor: Color,
        textPrimary: ColorProvider,
        textSecondary: ColorProvider,
        textMuted: ColorProvider,
        cyanTint: ColorProvider,
        greenTint: ColorProvider,
        isNarrow: Boolean,
        isCompact: Boolean,
        isMedium: Boolean,
        openHomeAction: androidx.glance.action.Action
    ) {
        val isMarkedPresent = AttendanceStatus.isAttended(attendanceStatus)
        val isMarkedAbsent = AttendanceStatus.isAbsent(attendanceStatus)

        val presentAction = actionRunCallback<MarkAttendanceCallback>(
            actionParametersOf(
                ClassIdParamKey to session.id,
                CourseIdParamKey to session.courseId,
                StatusParamKey to "present"
            )
        )

        val absentAction = actionRunCallback<MarkAttendanceCallback>(
            actionParametersOf(
                ClassIdParamKey to session.id,
                CourseIdParamKey to session.courseId,
                StatusParamKey to "absent"
            )
        )

        val timeBadge = rememberClassTimeLabel(session.startTime, session.endTime)

        val rowVertPad = when {
            isCompact -> 4.5.dp
            isMedium -> 5.dp
            else -> 7.dp
        }
        val stripeH = if (isCompact || isMedium) 22.dp else 25.dp

        Row(
            modifier = GlanceModifier
                .fillMaxWidth()
                .cornerRadius(15.dp)
                .background(ImageProvider(R.drawable.widget_row_glass))
                .padding(horizontal = 9.dp, vertical = rowVertPad),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left Split-Time Column
            if (!isNarrow) {
                Column(
                    modifier = GlanceModifier.width(38.dp).clickable(openHomeAction),
                    horizontalAlignment = Alignment.End
                ) {
                    Text(
                        text = session.startTime.take(5),
                        style = TextStyle(
                            color = textPrimary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1
                    )
                    Text(
                        text = session.endTime.take(5),
                        style = TextStyle(
                            color = textMuted,
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        maxLines = 1
                    )
                }
                Spacer(modifier = GlanceModifier.width(7.dp))
            }

            // Course Accent Vertical Capsule
            val activeStripe = when {
                isMarkedPresent -> Color(0xFF30D158)
                isMarkedAbsent -> Color(0xFFFF453A)
                else -> stripeColor
            }
            Box(
                modifier = GlanceModifier
                    .width(3.dp)
                    .height(stripeH)
                    .cornerRadius(2.dp)
                    .background(activeStripe)
            ) {}

            Spacer(modifier = GlanceModifier.width(7.dp))

            // Course Details Column
            Column(
                modifier = GlanceModifier
                    .defaultWeight()
                    .clickable(openHomeAction)
            ) {
                val titleText = if (!courseCode.isNullOrBlank() && !subjectName.startsWith(courseCode, ignoreCase = true)) {
                    "$courseCode • $subjectName"
                } else {
                    subjectName
                }
                Text(
                    text = titleText,
                    style = TextStyle(
                        color = textPrimary,
                        fontSize = if (isCompact) 11.5.sp else 12.5.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1
                )

                val metaText = buildString {
                    if (!session.room.isNullOrBlank()) append(session.room)
                    else if (isNarrow) append("${session.startTime.take(5)}–${session.endTime.take(5)}")
                    if (timeBadge != null) {
                        if (isNotEmpty()) append(" • ")
                        append(timeBadge.first)
                    }
                }
                if (metaText.isNotEmpty()) {
                    val metaColor = when (timeBadge?.second) {
                        "now" -> greenTint
                        "soon" -> cyanTint
                        else -> textSecondary
                    }
                    Text(
                        text = metaText,
                        style = TextStyle(
                            color = metaColor,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        maxLines = 1
                    )
                }
            }

            Spacer(modifier = GlanceModifier.width(6.dp))

            // 1-Tap Attendance Pills
            when {
                isMarkedPresent -> {
                    Box(
                        modifier = GlanceModifier
                            .cornerRadius(100.dp)
                            .background(ImageProvider(R.drawable.widget_present_pill_bg))
                            .padding(horizontal = if (isNarrow) 7.dp else 8.dp, vertical = 3.5.dp)
                            .clickable(presentAction),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (isNarrow) "✓" else "✓ Present",
                            style = TextStyle(
                                color = greenTint,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1
                        )
                    }
                }
                isMarkedAbsent -> {
                    Box(
                        modifier = GlanceModifier
                            .cornerRadius(100.dp)
                            .background(ImageProvider(R.drawable.widget_absent_pill_bg))
                            .padding(horizontal = if (isNarrow) 7.dp else 8.dp, vertical = 3.5.dp)
                            .clickable(absentAction),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (isNarrow) "✕" else "✕ Absent",
                            style = TextStyle(
                                color = ColorProvider(R.color.widget_red_tint),
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1
                        )
                    }
                }
                else -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = GlanceModifier
                                .cornerRadius(100.dp)
                                .background(ImageProvider(R.drawable.widget_present_pill_bg))
                                .padding(horizontal = 6.5.dp, vertical = 3.5.dp)
                                .clickable(presentAction),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "✓",
                                style = TextStyle(
                                    color = greenTint,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }

                        Spacer(modifier = GlanceModifier.width(4.dp))

                        Box(
                            modifier = GlanceModifier
                                .cornerRadius(100.dp)
                                .background(ImageProvider(R.drawable.widget_absent_pill_bg))
                                .padding(horizontal = 6.5.dp, vertical = 3.5.dp)
                                .clickable(absentAction),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "✕",
                                style = TextStyle(
                                    color = ColorProvider(R.color.widget_red_tint),
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                    }
                }
            }
        }
    }

    private fun rememberClassTimeLabel(startTime: String, endTime: String): Pair<String, String>? {
        return try {
            val now = java.time.LocalTime.now()
            val nowMins = now.hour * 60 + now.minute
            val sp = startTime.take(5).split(":")
            val ep = endTime.take(5).split(":")
            val startMins = sp[0].toInt() * 60 + sp[1].toInt()
            val endMins = ep[0].toInt() * 60 + ep[1].toInt()
            when {
                nowMins in startMins until endMins -> "NOW" to "now"
                nowMins < startMins -> {
                    val diff = startMins - nowMins
                    if (diff < 60) "IN ${diff}M" to "soon" else null
                }
                else -> "DONE" to "done"
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun rememberTodayFormatted(): String {
        return try {
            LocalDate.now().format(DateTimeFormatter.ofPattern("EEE, d MMM", Locale.US))
        } catch (_: Exception) {
            "Today"
        }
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

internal fun resolveSystemWidgetCornerDp(context: Context): Float {
    val fallback = 24f
    return try {
        val id = android.R.dimen.system_app_widget_background_radius
        val px = context.resources.getDimension(id)
        val density = context.resources.displayMetrics.density.coerceAtLeast(1f)
        val dp = px / density
        if (dp in 12f..36f) dp else fallback
    } catch (_: Throwable) {
        fallback
    }
}
