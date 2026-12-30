package com.anish18.classflow.core.alarm

import android.content.Context
import android.util.Log
import com.anish18.classflow.core.data.database.TimetableDatabase
import com.anish18.classflow.core.data.model.Attendance
import com.anish18.classflow.core.data.model.AttendanceStatus
import com.anish18.classflow.core.data.model.ClassSession
import com.anish18.classflow.core.data.model.Course
import com.anish18.classflow.core.data.model.Holiday
import com.anish18.classflow.core.data.model.Semester
import com.anish18.classflow.core.data.model.isActiveOnDate
import com.anish18.classflow.core.data.model.parseMarkedAtEpochMillis
import com.anish18.classflow.core.data.util.TimeParser
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class LiveClassNotificationState(
    val classId: String,
    val courseId: String,
    val title: String,
    val subtitle: String,
    val endTimeMillis: Long,
    val durationMillis: Long,
    val occurrenceDate: String = LocalDate.now().toString()
)

object LiveClassNotificationUpdater {

    suspend fun update(context: Context) = withContext(Dispatchers.IO) {
        val prefs = context.getSharedPreferences("classflow_prefs", Context.MODE_PRIVATE)
        val liveEnabled = prefs.getBoolean("live_class_notification_enabled", true)
        if (!liveEnabled || !NotificationHelper.canPostNotifications(context)) {
            NotificationHelper.dismissLiveOngoingClassNotification(context)
            return@withContext
        }

        try {
            val db = TimetableDatabase.getInstance(context)
            val now = LocalDateTime.now()
            val today = now.toLocalDate()
            val todayStr = today.toString()
            val yesterdayStr = today.minusDays(1).toString()
            val activeSemester = db.semesterDao().getActiveSemester() ?: run {
                NotificationHelper.dismissLiveOngoingClassNotification(context)
                return@withContext
            }

            val classes = db.classSessionDao().getClassesBySemester(activeSemester.id)
            val courses = db.courseDao().getCoursesBySemester(activeSemester.id)
            val attendances = (
                db.attendanceDao().getAttendanceForDateOrShiftedTo(todayStr) +
                    db.attendanceDao().getAttendanceForDateOrShiftedTo(yesterdayStr)
                ).distinctBy { it.id }
            val holidays = db.holidayDao().getAllHolidays()
                .filter { it.date.trim() == todayStr || it.date.trim() == yesterdayStr }

            val state = computeLiveClassNotificationState(
                now = now,
                zoneId = ZoneId.systemDefault(),
                activeSemester = activeSemester,
                classes = classes,
                courses = courses,
                todayAttendances = attendances,
                todayHolidays = holidays
            )

            if (state == null) {
                NotificationHelper.dismissLiveOngoingClassNotification(context)
            } else {
                NotificationHelper.showLiveOngoingClassNotification(
                    context = context,
                    classId = state.classId,
                    courseId = state.courseId,
                    title = state.title,
                    subtitle = state.subtitle,
                    endTimeMillis = state.endTimeMillis,
                    durationMillis = state.durationMillis,
                    occurrenceDate = state.occurrenceDate
                )
            }
        } catch (e: Exception) {
            Log.e("LiveClassUpdater", "Failed updating live class notification", e)
        }
    }

    internal fun computeLiveClassNotificationState(
        now: LocalDateTime,
        zoneId: ZoneId,
        activeSemester: Semester?,
        classes: List<ClassSession>,
        courses: List<Course>,
        todayAttendances: List<Attendance>,
        todayHolidays: List<Holiday>
    ): LiveClassNotificationState? {
        if (activeSemester == null) return null
        val today = now.toLocalDate()
        val todayStr = today.toString()
        val yesterday = today.minusDays(1)
        val yesterdayStr = yesterday.toString()
        if (todayStr < activeSemester.startDate || todayStr > activeSemester.endDate) return null

        val academicHolidayDates = todayHolidays
            .filter { it.isAcademic }
            .map { it.date.trim() }
            .toSet()
        val isTodayHoliday = academicHolidayDates.contains(todayStr)
        val isYesterdayHoliday = academicHolidayDates.contains(yesterdayStr)

        val courseById = courses.associateBy { it.id }
        val sessionById = classes.associateBy { it.id }
        val attendanceByClassToday = todayAttendances
            .filter { it.date.trim() == todayStr }
            .sortedBy { parseMarkedAtEpochMillis(it.markedAt) }
            .mapNotNull { att -> att.classId?.let { it to att } }
            .toMap()
        val attendanceByClassYesterday = todayAttendances
            .filter { it.date.trim() == yesterdayStr }
            .sortedBy { parseMarkedAtEpochMillis(it.markedAt) }
            .mapNotNull { att -> att.classId?.let { it to att } }
            .toMap()

        data class Occurrence(
            val classId: String,
            val courseId: String,
            val course: Course?,
            val startDateTime: LocalDateTime,
            val endDateTime: LocalDateTime,
            val startLabel: String,
            val roomLabel: String?,
            val markedStatus: String?,
            val occurrenceDate: String
        )

        val occurrences = mutableListOf<Occurrence>()

        if (!isTodayHoliday) {
            for (session in classes) {
                if (!session.isActiveOnDate(today)) continue
                val record = attendanceByClassToday[session.id]
                val status = record?.status
                if (AttendanceStatus.isCancelled(status) ||
                    AttendanceStatus.isHoliday(status) ||
                    AttendanceStatus.isShifted(status)
                ) {
                    continue
                }
                val startTime = parseLocalTime(session.startTime) ?: continue
                val endTime = parseLocalTime(session.endTime) ?: continue
                val startDt = today.atTime(startTime)
                val endDt = today.atTime(endTime)
                if (!endDt.isAfter(startDt)) continue
                val course = courseById[session.courseId]
                val room = session.room?.takeIf { it.isNotBlank() } ?: course?.room?.takeIf { it.isNotBlank() }
                occurrences += Occurrence(
                    classId = session.id,
                    courseId = session.courseId,
                    course = course,
                    startDateTime = startDt,
                    endDateTime = endDt,
                    startLabel = session.startTime,
                    roomLabel = room,
                    markedStatus = status,
                    occurrenceDate = todayStr
                )
            }
        }

        // Include classes shifted onto today, AND overnight classes shifted onto yesterday still active now.
        for (att in todayAttendances) {
            if (!AttendanceStatus.isShifted(att.status)) continue
            val destStr = att.shiftedToDate?.trim() ?: continue
            val baseDate = when {
                destStr == todayStr && !isTodayHoliday -> today
                destStr == yesterdayStr && !isYesterdayHoliday -> yesterday
                else -> continue
            }
            val session = att.classId?.let { sessionById[it] } ?: continue
            val startStr = att.shiftedStartTime?.takeIf { it.isNotBlank() } ?: session.startTime
            val endStr = att.shiftedEndTime?.takeIf { it.isNotBlank() } ?: session.endTime
            val startTime = parseLocalTime(startStr) ?: continue
            val endTime = parseLocalTime(endStr) ?: continue
            val startDt = baseDate.atTime(startTime)
            var endDt = baseDate.atTime(endTime)
            val isOvernight = !endDt.isAfter(startDt)
            if (isOvernight) {
                endDt = endDt.plusDays(1)
            }
            // Only keep yesterday's shifted class if it crosses midnight into today
            if (baseDate == yesterday && !isOvernight) continue

            val course = courseById[session.courseId]
            val room = att.shiftedRoom?.takeIf { it.isNotBlank() }
                ?: session.room?.takeIf { it.isNotBlank() }
                ?: course?.room?.takeIf { it.isNotBlank() }
            val destAttendanceMap = if (baseDate == yesterday) attendanceByClassYesterday else attendanceByClassToday
            val destMarkedStatus = destAttendanceMap[session.id]
                ?.status
                ?.takeIf { !AttendanceStatus.isShifted(it) }
            occurrences += Occurrence(
                classId = session.id,
                courseId = session.courseId,
                course = course,
                startDateTime = startDt,
                endDateTime = endDt,
                startLabel = startStr,
                roomLabel = room,
                markedStatus = destMarkedStatus,
                occurrenceDate = destStr
            )
        }

        val sorted = occurrences.sortedBy { it.startDateTime }
        val current = sorted.firstOrNull { !now.isBefore(it.startDateTime) && now.isBefore(it.endDateTime) }
            ?: return null

        val next = sorted.firstOrNull {
            !it.startDateTime.isBefore(current.endDateTime) &&
                (it.classId != current.classId || it.startDateTime != current.startDateTime)
        }

        val courseCode = current.course?.shortName?.takeIf { it.isNotBlank() }
            ?: current.course?.name?.takeIf { it.isNotBlank() }
            ?: "Class"
        val courseName = current.course?.name?.takeIf { it.isNotBlank() } ?: courseCode
        val title = if (courseCode != courseName) "$courseCode • $courseName" else courseName

        val roomPart = current.roomLabel?.let { "Room $it" }
        val statusPart = when {
            AttendanceStatus.isAttended(current.markedStatus) -> "Present"
            AttendanceStatus.isAbsent(current.markedStatus) -> "Absent"
            else -> null
        }
        val nextPart = if (next != null) {
            val nextCode = next.course?.shortName?.takeIf { it.isNotBlank() }
                ?: next.course?.name?.takeIf { it.isNotBlank() }
                ?: "Next class"
            val nextRoom = next.roomLabel?.let { " • $it" } ?: ""
            "Next: $nextCode$nextRoom at ${next.startLabel}"
        } else {
            "Last class today"
        }

        val subtitle = listOfNotNull(roomPart, statusPart, nextPart).joinToString(" • ")
        val nowMillis = now.atZone(zoneId).toInstant().toEpochMilli()
        val endMillis = current.endDateTime.atZone(zoneId).toInstant().toEpochMilli()

        return LiveClassNotificationState(
            classId = current.classId,
            courseId = current.courseId,
            title = title,
            subtitle = subtitle,
            endTimeMillis = endMillis,
            durationMillis = (endMillis - nowMillis).coerceAtLeast(1_000L),
            occurrenceDate = current.occurrenceDate
        )
    }

    private fun parseLocalTime(raw: String): LocalTime? = TimeParser.parseLocalTimeOrNull(raw)
}
