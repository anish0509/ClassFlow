package com.anish18.classflow.core.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.media.AudioManager
import android.os.Build
import android.util.Log
import com.anish18.classflow.core.data.model.Attendance
import com.anish18.classflow.core.data.model.AttendanceStatus
import com.anish18.classflow.core.data.model.ClassSession
import com.anish18.classflow.core.data.model.Course
import com.anish18.classflow.core.data.model.Exam
import com.anish18.classflow.core.data.model.Holiday
import com.anish18.classflow.core.data.model.Semester
import com.anish18.classflow.core.data.model.Task
import com.anish18.classflow.core.data.model.isActiveOnDate
import com.anish18.classflow.core.data.model.matchesClampedMonthlyDay
import com.anish18.classflow.core.data.model.matchesClampedYearlyDate
import com.anish18.classflow.core.data.model.parseMarkedAtEpochMillis
import com.anish18.classflow.core.data.util.TimeParser
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.Locale

internal data class ClassReminderPlan(
    val alarmId: Int,
    val sessionId: String,
    val courseId: String,
    val occurrenceDate: LocalDate,
    val fireDateTime: LocalDateTime,
    val title: String,
    val message: String,
    val isRecurring: Boolean,
    val isShiftedOccurrence: Boolean = false,
    val scheduledStartTime: String? = null
)

internal data class TaskReminderPlan(
    val alarmId: Int,
    val taskId: String,
    val title: String,
    val message: String,
    val fireDateTime: LocalDateTime
)

internal data class ExamReminderPlan(
    val alarmId: Int,
    val examId: Long,
    val courseId: String?,
    val title: String,
    val message: String,
    val fireDateTime: LocalDateTime
)

internal data class StudyModeBlockTrigger(
    val alarmId: Int,
    val action: String,
    val fireDateTime: LocalDateTime,
    val dayOfWeek: DayOfWeek
)

object AlarmScheduler {

    private const val TAG = "AlarmScheduler"
    private const val PREFS_NAME = "classflow_prefs"
    private const val TRACKED_CLASS_IDS = "scheduled_ids_class"
    private const val TRACKED_STUDY_IDS = "scheduled_ids_study"
    private const val TRACKED_TASK_IDS = "scheduled_ids_task"
    private const val TRACKED_EXAM_IDS = "scheduled_ids_exam"
    private const val TRACKED_LIVE_IDS = "scheduled_ids_live"
    private const val DAILY_DIGEST_ID = 18_000_001
    private const val MIDNIGHT_WIDGET_REFRESH_ID = 18_000_003
    private val scheduleLock = Any()

    @Volatile
    private var lastFullRescheduleAtMs: Long = 0L

    /** Prevents back-to-back BootReceiver + MainApplication full reschedules within [windowMs]. */
    fun tryClaimFullReschedule(windowMs: Long = 3_000L): Boolean = synchronized(scheduleLock) {
        val now = System.currentTimeMillis()
        if (now - lastFullRescheduleAtMs in 0L until windowMs) {
            false
        } else {
            lastFullRescheduleAtMs = now
            true
        }
    }

    internal fun classAlarmId(sessionId: String): Int =
        (sessionId.hashCode() and 0x7FFFFFFF) % 2_000_000

    internal fun shiftedClassAlarmId(attendanceId: String): Int =
        ((attendanceId.hashCode() and 0x7FFFFFFF) % 1_000_000) + 2_000_000

    private fun studyMuteId(sessionId: String): Int =
        ((sessionId.hashCode() and 0x7FFFFFFF) % 2_000_000) + 3_000_000

    private fun studyUnmuteId(sessionId: String): Int =
        ((sessionId.hashCode() and 0x7FFFFFFF) % 2_000_000) + 6_000_000

    internal fun taskAlarmId(taskId: String): Int =
        ((taskId.hashCode() and 0x7FFFFFFF) % 2_000_000) + 9_000_000

    internal fun examAlarmId(examId: Long): Int =
        ((examId and 0x7FFFFFFFL) % 2_000_000L).toInt() + 12_000_000

    private fun liveClassStartId(sessionId: String): Int =
        ((sessionId.hashCode() and 0x7FFFFFFF) % 1_000_000) + 15_000_000

    private fun liveClassEndId(sessionId: String): Int =
        ((sessionId.hashCode() and 0x7FFFFFFF) % 1_000_000) + 16_000_000

    private fun liveShiftedStartId(attendanceId: String): Int =
        ((attendanceId.hashCode() and 0x7FFFFFFF) % 500_000) + 17_000_000

    private fun liveShiftedEndId(attendanceId: String): Int =
        ((attendanceId.hashCode() and 0x7FFFFFFF) % 500_000) + 17_500_000

    internal fun parseIsoDate(raw: String?): LocalDate? {
        val cleaned = raw?.trim().orEmpty()
        if (cleaned.isEmpty()) return null
        return runCatching { LocalDate.parse(cleaned) }.getOrNull()
    }

    internal fun isDateWithinSemester(date: LocalDate, activeSemester: Semester?): Boolean {
        if (activeSemester == null) return false
        val start = parseIsoDate(activeSemester.startDate)
        val end = parseIsoDate(activeSemester.endDate)
        if (start != null && date.isBefore(start)) return false
        if (end != null && date.isAfter(end)) return false
        return true
    }

    internal fun isSemesterEndedOn(date: LocalDate, activeSemester: Semester?): Boolean {
        if (activeSemester == null) return true
        val end = parseIsoDate(activeSemester.endDate)
        return end != null && date.isAfter(end)
    }

    private fun scheduleBroadcastAlarm(
        context: Context,
        id: Int,
        timeInMillis: Long,
        intent: Intent
    ) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            id,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (alarmManager.canScheduleExactAlarms()) {
                    alarmManager.setExactAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        timeInMillis,
                        pendingIntent
                    )
                } else {
                    alarmManager.setAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        timeInMillis,
                        pendingIntent
                    )
                }
            } else {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    timeInMillis,
                    pendingIntent
                )
            }
        } catch (e: SecurityException) {
            Log.w(TAG, "Exact alarm denied for id=$id; falling back to inexact alarm", e)
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                timeInMillis,
                pendingIntent
            )
        } catch (e: Exception) {
            Log.w(TAG, "Failed to schedule alarm id=$id", e)
        }
    }

    fun scheduleExactAlarm(
        context: Context,
        id: Int,
        title: String,
        message: String,
        timeInMillis: Long,
        courseId: String? = null,
        classId: String? = null,
        isRecurring: Boolean = false,
        extraType: String = "class",
        taskId: String? = null,
        examId: Long? = null,
        occurrenceDate: String? = null,
        isShiftedOccurrence: Boolean = false,
        scheduledStartTime: String? = null
    ) {
        val intent = Intent(context, NotificationReceiver::class.java).apply {
            putExtra("id", id)
            putExtra("title", title)
            putExtra("message", message)
            putExtra("exact_time_ms", timeInMillis)
            putExtra("is_recurring", isRecurring)
            putExtra("reminder_type", extraType)
            putExtra("is_shifted_occurrence", isShiftedOccurrence)
            if (courseId != null) putExtra("courseId", courseId)
            if (classId != null) putExtra("classId", classId)
            if (taskId != null) putExtra("taskId", taskId)
            if (examId != null) putExtra("examId", examId)
            if (occurrenceDate != null) putExtra("occurrence_date", occurrenceDate)
            if (scheduledStartTime != null) putExtra("scheduled_start_time", scheduledStartTime)
        }
        scheduleBroadcastAlarm(context, id, timeInMillis, intent)
    }

    fun cancelReminder(context: Context, id: Int, action: String? = null) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, NotificationReceiver::class.java).apply {
            if (action != null) this.action = action
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            id,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pendingIntent != null) {
            alarmManager.cancel(pendingIntent)
            pendingIntent.cancel()
        }
    }

    fun scheduleStudyModeActionAlarm(
        context: Context,
        id: Int,
        action: String,
        timeInMillis: Long
    ) {
        val intent = Intent(context, NotificationReceiver::class.java).apply {
            putExtra("id", id)
            putExtra("study_mode_action", action)
            putExtra("exact_time_ms", timeInMillis)
        }
        scheduleBroadcastAlarm(context, id, timeInMillis, intent)
    }

    /** Lightweight daily alarm to refresh widgets after midnight rollover. */
    fun scheduleMidnightWidgetRefresh(context: Context) {
        val nextMidnight = LocalDate.now().plusDays(1).atTime(0, 0, 5)
        val triggerMillis = nextMidnight.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val intent = Intent(context, NotificationReceiver::class.java).apply {
            action = NotificationHelper.ACTION_MIDNIGHT_WIDGET_REFRESH
        }
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pi = PendingIntent.getBroadcast(
            context,
            MIDNIGHT_WIDGET_REFRESH_ID,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        try {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pi)
        } catch (e: Exception) {
            Log.w(TAG, "Failed to schedule midnight widget refresh", e)
        }
    }

    private fun loadTrackedIds(prefs: SharedPreferences, key: String): Set<Int> {
        return prefs.getStringSet(key, emptySet())
            ?.mapNotNull { it.toIntOrNull() }
            ?.toSet()
            ?: emptySet()
    }

    private fun saveTrackedIds(prefs: SharedPreferences, key: String, ids: Set<Int>) {
        prefs.edit()
            .putStringSet(key, ids.map { it.toString() }.toSet())
            .apply()
    }

    private fun cancelAllTrackedAndExtra(
        context: Context,
        prefs: SharedPreferences,
        key: String,
        extraIds: Iterable<Int> = emptyList(),
        action: String? = null
    ) {
        val all = HashSet<Int>(loadTrackedIds(prefs, key))
        all.addAll(extraIds)
        all.forEach { cancelReminder(context, it, action) }
        saveTrackedIds(prefs, key, emptySet())
    }

    /**
     * Pure planner for next regular or special class reminder within the active semester bounds.
     * Skips academic holidays, cancelled/holiday/shifted-away dates, and stops past semester endDate.
     */
    internal fun computeNextClassTrigger(
        session: ClassSession,
        course: Course?,
        activeSemester: Semester?,
        attendances: List<Attendance>,
        holidays: List<Holiday>,
        bufferMinutes: Int,
        now: LocalDateTime = LocalDateTime.now(),
        minOccurrenceDate: LocalDate? = null
    ): ClassReminderPlan? {
        if (activeSemester == null) return null
        if (session.semesterId != null && session.semesterId != activeSemester.id) return null

        val today = now.toLocalDate()
        if (isSemesterEndedOn(today, activeSemester)) return null

        val startTime = parseLocalTime(session.startTime) ?: return null
        val semStart = parseIsoDate(activeSemester.startDate)
        val semEnd = parseIsoDate(activeSemester.endDate)
        var scanStart = if (semStart != null && today.isBefore(semStart)) semStart else today
        if (minOccurrenceDate != null && scanStart.isBefore(minOccurrenceDate)) {
            scanStart = minOccurrenceDate
        }
        val scanLimit = semEnd ?: scanStart.plusDays(365)
        if (scanStart.isAfter(scanLimit)) return null

        val academicHolidays = holidays.asSequence()
            .filter { it.isAcademic }
            .map { it.date.trim() }
            .toSet()

        val attByDate = attendances.asSequence()
            .filter { it.classId == session.id }
            .sortedBy { parseMarkedAtEpochMillis(it.markedAt) }
            .associateBy { it.date.trim() }

        val safeBuffer = bufferMinutes.coerceAtLeast(0).toLong()
        val isOneTime = session.repeatMode.equals("once", ignoreCase = true) || session.isExtra

        fun evaluateCandidate(candidateDate: LocalDate, isRecurring: Boolean): ClassReminderPlan? {
            if (!isDateWithinSemester(candidateDate, activeSemester)) return null
            val dateStr = candidateDate.toString()
            if (academicHolidays.contains(dateStr)) return null
            val existingStatus = attByDate[dateStr]?.status
            if (AttendanceStatus.isCancelled(existingStatus) ||
                AttendanceStatus.isHoliday(existingStatus) ||
                AttendanceStatus.isShifted(existingStatus)
            ) {
                return null
            }

            val classStartDt = candidateDate.atTime(startTime)
            var triggerDt = classStartDt.minusMinutes(safeBuffer)
            var wasClamped = false
            if (!triggerDt.isAfter(now)) {
                if (classStartDt.isAfter(now)) {
                    triggerDt = now.plusSeconds(2)
                    wasClamped = true
                } else {
                    return null
                }
            }

            val isSpecial = !session.repeatMode.equals("weekly", ignoreCase = true) || session.isExtra
            val prefix = if (isSpecial) {
                "✦ ${session.repeatMode.replaceFirstChar { it.uppercase(Locale.ROOT) }}: "
            } else {
                ""
            }
            val title = when {
                course != null && wasClamped -> "${prefix}${course.name} is starting now"
                course != null -> "${prefix}${course.name} starts in $safeBuffer min"
                wasClamped -> "${prefix}Class is starting now"
                else -> "${prefix}Class starts in $safeBuffer min"
            }
            val room = session.room?.takeIf { it.isNotBlank() }
                ?: course?.room?.takeIf { it.isNotBlank() }
                ?: "N/A"
            val message = "Room: $room | Time: ${session.startTime}"

            return ClassReminderPlan(
                alarmId = classAlarmId(session.id),
                sessionId = session.id,
                courseId = session.courseId,
                occurrenceDate = candidateDate,
                fireDateTime = triggerDt,
                title = title,
                message = message,
                isRecurring = isRecurring,
                isShiftedOccurrence = false,
                scheduledStartTime = session.startTime
            )
        }

        if (isOneTime) {
            val extraDate = parseIsoDate(session.extraDate) ?: return null
            if (extraDate.isBefore(scanStart)) return null
            return evaluateCandidate(extraDate, isRecurring = false)
        }

        return when (session.repeatMode.lowercase(Locale.ROOT)) {
            "monthly" -> {
                val anchor = parseIsoDate(session.extraDate) ?: return null
                var monthCursor = (if (scanStart.isBefore(anchor)) anchor else scanStart).withDayOfMonth(1)
                var attempts = 0
                while (!monthCursor.isAfter(scanLimit.withDayOfMonth(1)) && attempts < 24) {
                    val candidate = monthCursor.withDayOfMonth(anchor.dayOfMonth.coerceAtMost(monthCursor.lengthOfMonth()))
                    if (matchesClampedMonthlyDay(candidate, anchor) && !candidate.isBefore(scanStart)) {
                        evaluateCandidate(candidate, isRecurring = true)?.let { return it }
                    }
                    monthCursor = monthCursor.plusMonths(1)
                    attempts++
                }
                null
            }
            "yearly" -> {
                val anchor = parseIsoDate(session.extraDate) ?: return null
                var year = maxOf(scanStart.year, anchor.year)
                var attempts = 0
                while (attempts < 4) {
                    val day = anchor.dayOfMonth.coerceAtMost(anchor.withYear(year).lengthOfMonth())
                    val candidate = LocalDate.of(year, anchor.month, day)
                    if (candidate.isAfter(scanLimit)) break
                    if (matchesClampedYearlyDate(candidate, anchor) && !candidate.isBefore(scanStart)) {
                        evaluateCandidate(candidate, isRecurring = true)?.let { return it }
                    }
                    year++
                    attempts++
                }
                null
            }
            "bi-weekly", "biweekly" -> {
                // Anchor strictly determines the 14-day cadence, matching ClassSession.isActiveOnDate().
                val anchor = parseIsoDate(session.extraDate) ?: return null
                var candidate = if (scanStart.isBefore(anchor)) anchor else {
                    val daysBetween = ChronoUnit.DAYS.between(anchor, scanStart)
                    val periods = (daysBetween + 13L) / 14L
                    anchor.plusDays(periods * 14L)
                }
                while (!candidate.isAfter(scanLimit)) {
                    if (session.isActiveOnDate(candidate)) {
                        evaluateCandidate(candidate, isRecurring = true)?.let { return it }
                    }
                    candidate = candidate.plusWeeks(2)
                }
                null
            }
            else -> {
                val dayOfWeek = parseDayOfWeek(session.dayOfWeek.trim()) ?: return null
                var candidate = scanStart.with(TemporalAdjusters.nextOrSame(dayOfWeek))
                var weeksChecked = 0
                while (!candidate.isAfter(scanLimit) && weeksChecked < 53) {
                    evaluateCandidate(candidate, isRecurring = true)?.let { return it }
                    candidate = candidate.plusWeeks(1)
                    weeksChecked++
                }
                null
            }
        }
    }

    internal fun computeShiftedClassTriggers(
        classes: List<ClassSession>,
        courses: List<Course>,
        activeSemester: Semester?,
        attendances: List<Attendance>,
        holidays: List<Holiday>,
        bufferMinutes: Int,
        now: LocalDateTime = LocalDateTime.now()
    ): List<ClassReminderPlan> {
        if (activeSemester == null || isSemesterEndedOn(now.toLocalDate(), activeSemester)) {
            return emptyList()
        }
        val sessionById = classes.associateBy { it.id }
        val courseById = courses.associateBy { it.id }
        val academicHolidays = holidays.asSequence()
            .filter { it.isAcademic }
            .map { it.date.trim() }
            .toSet()

        val safeBuffer = bufferMinutes.coerceAtLeast(0).toLong()
        val results = mutableListOf<ClassReminderPlan>()

        for (att in attendances) {
            if (!AttendanceStatus.isShifted(att.status)) continue
            val destDateStr = att.shiftedToDate?.trim().orEmpty()
            val destDate = parseIsoDate(destDateStr) ?: continue
            if (!isDateWithinSemester(destDate, activeSemester)) continue
            if (academicHolidays.contains(destDateStr)) continue

            val session = att.classId?.let { sessionById[it] } ?: continue
            val startRaw = att.shiftedStartTime?.takeIf { it.isNotBlank() } ?: session.startTime
            val startTime = parseLocalTime(startRaw) ?: continue
            val classStartDt = destDate.atTime(startTime)
            var triggerDt = classStartDt.minusMinutes(safeBuffer)
            var wasClamped = false
            if (!triggerDt.isAfter(now)) {
                if (classStartDt.isAfter(now)) {
                    triggerDt = now.plusSeconds(2)
                    wasClamped = true
                } else {
                    continue
                }
            }

            val course = courseById[session.courseId]
            val room = att.shiftedRoom?.takeIf { it.isNotBlank() }
                ?: session.room?.takeIf { it.isNotBlank() }
                ?: course?.room?.takeIf { it.isNotBlank() }
                ?: "N/A"
            val title = when {
                course != null && wasClamped -> "✦ Shifted: ${course.name} is starting now"
                course != null -> "✦ Shifted: ${course.name} starts in $safeBuffer min"
                wasClamped -> "✦ Shifted class is starting now"
                else -> "✦ Shifted class starts in $safeBuffer min"
            }

            results += ClassReminderPlan(
                alarmId = shiftedClassAlarmId(att.id),
                sessionId = session.id,
                courseId = session.courseId,
                occurrenceDate = destDate,
                fireDateTime = triggerDt,
                title = title,
                message = "Room: $room | Time: $startRaw",
                isRecurring = false,
                isShiftedOccurrence = true,
                scheduledStartTime = startRaw
            )
        }
        return results
    }

    internal fun computeTaskReminderTriggers(
        tasks: List<Task>,
        courses: List<Course>,
        activeSemester: Semester?,
        enabled: Boolean,
        bufferMinutes: Int,
        now: LocalDateTime = LocalDateTime.now()
    ): List<TaskReminderPlan> {
        if (!enabled) return emptyList()
        val today = now.toLocalDate()
        val semEnded = isSemesterEndedOn(today, activeSemester)
        val semEnd = parseIsoDate(activeSemester?.endDate)
        val courseMap = courses.associateBy { it.id }
        val safeBuffer = bufferMinutes.coerceAtLeast(0).toLong()

        val plans = mutableListOf<TaskReminderPlan>()
        for (task in tasks) {
            if (!task.status.equals("pending", ignoreCase = true) || task.dueDate.isNullOrBlank()) continue
            val isCourseLinked = !task.courseId.isNullOrBlank()
            if (isCourseLinked) {
                if (!courseMap.containsKey(task.courseId)) continue
                if (semEnded) continue
            }

            val dueDate = parseIsoDate(task.dueDate) ?: continue
            if (isCourseLinked && semEnd != null && dueDate.isAfter(semEnd)) continue

            val dueTime = parseLocalTime(task.dueTime ?: "09:00") ?: LocalTime.of(9, 0)
            val dueDt = dueDate.atTime(dueTime)
            var reminderDt = dueDt.minusMinutes(safeBuffer)
            var wasClamped = false
            if (!reminderDt.isAfter(now)) {
                if (dueDt.isAfter(now)) {
                    reminderDt = now.plusSeconds(2)
                    wasClamped = true
                } else {
                    continue
                }
            }

            val course = task.courseId?.let { courseMap[it] }
            val coursePrefix = if (course != null) "[${course.name}] " else ""
            val message = if (wasClamped) {
                "$coursePrefix\"${task.title}\" is due now!"
            } else {
                "$coursePrefix\"${task.title}\" is due in $safeBuffer mins!"
            }
            plans += TaskReminderPlan(
                alarmId = taskAlarmId(task.id),
                taskId = task.id,
                title = "Task Deadline Alert",
                message = message,
                fireDateTime = reminderDt
            )
        }
        return plans
    }

    internal fun computeExamReminderTriggers(
        exams: List<Exam>,
        courses: List<Course>,
        activeSemester: Semester?,
        enabled: Boolean,
        now: LocalDateTime = LocalDateTime.now()
    ): List<ExamReminderPlan> {
        if (!enabled || activeSemester == null) return emptyList()
        val today = now.toLocalDate()
        if (isSemesterEndedOn(today, activeSemester)) return emptyList()

        val courseMap = courses.associateBy { it.id }
        val plans = mutableListOf<ExamReminderPlan>()

        for (exam in exams) {
            if (exam.isCompleted) continue
            if (exam.semesterId != activeSemester.id) continue

            val examDate = parseIsoDate(exam.examDate) ?: continue
            val localTime = parseExamTime(exam.examTime.trim()) ?: continue
            val examDt = examDate.atTime(localTime)
            val bufferMins = exam.reminderMinutesBefore.toLong().coerceAtLeast(5L)
            var reminderDt = examDt.minusMinutes(bufferMins)

            if (!reminderDt.isAfter(now)) {
                if (examDt.isAfter(now)) {
                    reminderDt = now.plusSeconds(2)
                } else {
                    continue
                }
            }

            val course = courseMap[exam.courseId]
            val coursePrefix = if (course != null) "[${course.name}] " else ""
            val locationPart = if (!exam.location.isNullOrBlank()) " in ${exam.location}" else ""
            plans += ExamReminderPlan(
                alarmId = examAlarmId(exam.id),
                examId = exam.id,
                courseId = exam.courseId,
                title = "Upcoming Exam: ${exam.title}",
                message = "$coursePrefix${exam.examType} starts at ${exam.examTime}$locationPart",
                fireDateTime = reminderDt
            )
        }
        return plans
    }

    internal fun computeStudyModeBlockTriggers(
        classes: List<ClassSession>,
        activeSemester: Semester?,
        holidays: List<Holiday>,
        dndBufferMinutes: Int,
        now: LocalDateTime = LocalDateTime.now(),
        attendances: List<Attendance> = emptyList()
    ): Pair<Boolean, List<StudyModeBlockTrigger>> {
        if (activeSemester == null) return false to emptyList()
        val today = now.toLocalDate()
        if (isSemesterEndedOn(today, activeSemester)) return false to emptyList()

        val safeBuffer = dndBufferMinutes.coerceAtLeast(0)
        val semStart = parseIsoDate(activeSemester.startDate)
        val semEnd = parseIsoDate(activeSemester.endDate)
        val scanStart = if (semStart != null && today.isBefore(semStart)) semStart else today
        val scanLimit = semEnd ?: scanStart.plusDays(365)
        val academicHolidays = holidays.asSequence()
            .filter { it.isAcademic }
            .map { it.date.trim() }
            .toSet()

        val sessionById = classes.associateBy { it.id }
        val attByClassAndDate = attendances
            .filter { it.classId != null }
            .sortedBy { parseMarkedAtEpochMillis(it.markedAt) }
            .associateBy { "${it.classId}|${it.date.trim()}" }
        val shiftedByDestDate = attendances
            .filter { AttendanceStatus.isShifted(it.status) }
            .mapNotNull { att -> att.shiftedToDate?.trim()?.takeIf { it.isNotEmpty() }?.let { it to att } }
            .groupBy({ it.first }, { it.second })

        fun activeRangesForDate(date: LocalDate): List<ClassTimeRange> {
            if (!isDateWithinSemester(date, activeSemester)) return emptyList()
            val dateStr = date.toString()
            if (academicHolidays.contains(dateStr)) return emptyList()

            val ranges = mutableListOf<ClassTimeRange>()
            for (session in classes) {
                if (!session.isActiveOnDate(date)) continue
                val status = attByClassAndDate["${session.id}|$dateStr"]?.status
                if (AttendanceStatus.isCancelled(status) ||
                    AttendanceStatus.isHoliday(status) ||
                    AttendanceStatus.isShifted(status)
                ) {
                    continue
                }
                val startM = parseTimeToMinutes(session.startTime) ?: continue
                val endM = parseTimeToMinutes(session.endTime) ?: continue
                if (startM < endM) ranges += ClassTimeRange(startM, endM)
            }
            for (att in shiftedByDestDate[dateStr].orEmpty()) {
                val orig = att.classId?.let { sessionById[it] } ?: continue
                val startM = parseTimeToMinutes(att.shiftedStartTime?.takeIf { it.isNotBlank() } ?: orig.startTime) ?: continue
                var endM = parseTimeToMinutes(att.shiftedEndTime?.takeIf { it.isNotBlank() } ?: orig.endTime) ?: continue
                // Allow overnight shifted classes crossing midnight
                if (endM <= startM) endM += 24 * 60
                ranges += ClassTimeRange(startM, endM)
            }
            return mergeClassRanges(ranges)
        }

        val currentMinuteOfDay = now.hour * 60 + now.minute
        val activeToday = activeRangesForDate(today).any { range ->
            val bufferStartMin = range.startMinute - safeBuffer
            currentMinuteOfDay >= bufferStartMin && currentMinuteOfDay < range.endMinute
        }
        // Handle midnight wrap when tomorrow's early class pre-mute buffer begins tonight
        val activeTomorrowPreBuffer = activeRangesForDate(today.plusDays(1)).any { range ->
            val bufferStartMin = range.startMinute - safeBuffer
            bufferStartMin < 0 && currentMinuteOfDay >= (1440 + bufferStartMin)
        }
        // Handle overnight shifted class carrying over from yesterday
        val activeFromYesterday = activeRangesForDate(today.minusDays(1)).any { range ->
            range.endMinute > 1440 && currentMinuteOfDay < (range.endMinute - 1440)
        }
        val anyClassActiveNow = activeToday || activeTomorrowPreBuffer || activeFromYesterday

        val triggers = mutableListOf<StudyModeBlockTrigger>()
        val scheduledSlotsPerDay = IntArray(8)
        val maxHorizonEnd = minOf(scanLimit, scanStart.plusDays(14))
        var cursor = scanStart
        while (!cursor.isAfter(maxHorizonEnd) && triggers.size < 40) {
            val dayRanges = activeRangesForDate(cursor)
            val dow = cursor.dayOfWeek
            for (range in dayRanges) {
                val muteDt = cursor.atTime(range.startMinute / 60, range.startMinute % 60)
                    .minusMinutes(safeBuffer.toLong())
                val unmuteDt = cursor.atStartOfDay().plusMinutes(range.endMinute.toLong())
                val slotIdx = scheduledSlotsPerDay[dow.value]
                if (slotIdx < 48) {
                    var added = false
                    if (muteDt.isAfter(now)) {
                        triggers += StudyModeBlockTrigger(3_000_000 + (dow.value * 100) + slotIdx, "mute", muteDt, dow)
                        added = true
                    }
                    if (unmuteDt.isAfter(now)) {
                        triggers += StudyModeBlockTrigger(6_000_000 + (dow.value * 100) + slotIdx, "unmute", unmuteDt, dow)
                        added = true
                    }
                    if (added) {
                        scheduledSlotsPerDay[dow.value] = slotIdx + 1
                    }
                }
            }
            cursor = cursor.plusDays(1)
        }

        return anyClassActiveNow to triggers
    }

    fun scheduleLiveClassTriggers(
        context: Context,
        classes: List<ClassSession>,
        enabled: Boolean,
        activeSemester: Semester? = null,
        attendances: List<Attendance> = emptyList(),
        holidays: List<Holiday> = emptyList()
    ) = synchronized(scheduleLock) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val staticLiveIds = classes.flatMap { listOf(liveClassStartId(it.id), liveClassEndId(it.id)) }
        cancelAllTrackedAndExtra(
            context = context,
            prefs = prefs,
            key = TRACKED_LIVE_IDS,
            extraIds = staticLiveIds,
            action = NotificationHelper.ACTION_UPDATE_LIVE_CLASS
        )

        val today = LocalDate.now()
        if (!enabled || activeSemester == null || isSemesterEndedOn(today, activeSemester)) {
            NotificationHelper.dismissLiveOngoingClassNotification(context)
            return@synchronized
        }

        val zone = ZoneId.systemDefault()
        val nowMs = System.currentTimeMillis()
        val academicHolidays = holidays.asSequence()
            .filter { it.isAcademic }
            .map { it.date.trim() }
            .toSet()
        val attByClassAndDate = attendances
            .filter { it.classId != null }
            .sortedBy { parseMarkedAtEpochMillis(it.markedAt) }
            .associateBy { "${it.classId}|${it.date.trim()}" }
        val scheduledIds = mutableSetOf<Int>()

        classes.forEach { session ->
            val startMin = parseTimeToMinutes(session.startTime) ?: return@forEach
            val endMin = parseTimeToMinutes(session.endTime) ?: return@forEach
            if (endMin <= startMin) return@forEach

            var scheduledStart = false
            var scheduledEnd = false
            for (dayOffset in 0..6) {
                if (scheduledStart && scheduledEnd) break
                val date = today.plusDays(dayOffset.toLong())
                if (!isDateWithinSemester(date, activeSemester)) continue
                val dateStr = date.toString()
                if (academicHolidays.contains(dateStr)) continue
                if (!session.isActiveOnDate(date)) continue

                val status = attByClassAndDate["${session.id}|$dateStr"]?.status
                if (AttendanceStatus.isCancelled(status) ||
                    AttendanceStatus.isHoliday(status) ||
                    AttendanceStatus.isShifted(status)
                ) {
                    continue
                }

                val startMs = date.atTime(startMin / 60, startMin % 60)
                    .atZone(zone).toInstant().toEpochMilli()
                val endMs = date.atTime(endMin / 60, endMin % 60)
                    .atZone(zone).toInstant().toEpochMilli()

                if (!scheduledStart && startMs > nowMs) {
                    val alarmId = liveClassStartId(session.id)
                    val startIntent = Intent(context, NotificationReceiver::class.java).apply {
                        action = NotificationHelper.ACTION_UPDATE_LIVE_CLASS
                    }
                    scheduleBroadcastAlarm(context, alarmId, startMs, startIntent)
                    scheduledIds += alarmId
                    scheduledStart = true
                }
                if (!scheduledEnd && endMs > nowMs) {
                    val alarmId = liveClassEndId(session.id)
                    val endIntent = Intent(context, NotificationReceiver::class.java).apply {
                        action = NotificationHelper.ACTION_UPDATE_LIVE_CLASS
                    }
                    scheduleBroadcastAlarm(context, alarmId, endMs, endIntent)
                    scheduledIds += alarmId
                    scheduledEnd = true
                }
            }
        }

        // Also schedule boundaries for classes shifted onto yesterday (overnight) through next 6 days
        val sessionById = classes.associateBy { it.id }
        for (att in attendances) {
            if (!AttendanceStatus.isShifted(att.status)) continue
            val destDateStr = att.shiftedToDate?.trim() ?: continue
            val destDate = parseIsoDate(destDateStr) ?: continue
            if (destDate.isBefore(today.minusDays(1)) || destDate.isAfter(today.plusDays(6))) continue
            if (!isDateWithinSemester(destDate, activeSemester)) continue
            if (academicHolidays.contains(destDateStr)) continue

            val session = att.classId?.let { sessionById[it] } ?: continue
            val startMin = parseTimeToMinutes(att.shiftedStartTime ?: session.startTime) ?: continue
            val rawEndMin = parseTimeToMinutes(att.shiftedEndTime ?: session.endTime) ?: continue
            val isOvernight = rawEndMin <= startMin
            if (destDate.isBefore(today) && !isOvernight) continue

            val startMs = destDate.atTime(startMin / 60, startMin % 60)
                .atZone(zone).toInstant().toEpochMilli()
            val endDate = if (isOvernight) destDate.plusDays(1) else destDate
            val endMs = endDate.atTime(rawEndMin / 60, rawEndMin % 60)
                .atZone(zone).toInstant().toEpochMilli()
            if (startMs > nowMs) {
                val alarmId = liveShiftedStartId(att.id)
                val startIntent = Intent(context, NotificationReceiver::class.java).apply {
                    action = NotificationHelper.ACTION_UPDATE_LIVE_CLASS
                }
                scheduleBroadcastAlarm(context, alarmId, startMs, startIntent)
                scheduledIds += alarmId
            }
            if (endMs > nowMs) {
                val alarmId = liveShiftedEndId(att.id)
                val endIntent = Intent(context, NotificationReceiver::class.java).apply {
                    action = NotificationHelper.ACTION_UPDATE_LIVE_CLASS
                }
                scheduleBroadcastAlarm(context, alarmId, endMs, endIntent)
                scheduledIds += alarmId
            }
        }

        saveTrackedIds(prefs, TRACKED_LIVE_IDS, scheduledIds)
    }

    fun cancelStudyModeAlarm(context: Context, id: Int) {
        cancelReminder(context, id)
    }

    private fun pruneStaleFiredPrefs(prefs: SharedPreferences, today: LocalDate) {
        val cutoff = today.minusDays(7)
        val editor = prefs.edit()
        var removedAny = false
        for ((key, value) in prefs.all) {
            if (key.startsWith("last_fired_occ_")) {
                val rawDate = (value as? String)?.substringBefore('|')
                val parsed = parseIsoDate(rawDate)
                if (parsed == null || parsed.isBefore(cutoff)) {
                    editor.remove(key)
                    removedAny = true
                }
            } else if (key.startsWith("last_fired_shift_")) {
                val rawDate = key.substringAfterLast('_')
                val parsed = parseIsoDate(rawDate)
                if (parsed == null || parsed.isBefore(cutoff)) {
                    editor.remove(key)
                    removedAny = true
                }
            }
        }
        if (removedAny) editor.apply()
    }

    fun rescheduleAllReminders(
        context: Context,
        classes: List<ClassSession>,
        courses: List<Course>,
        enabled: Boolean,
        bufferMinutes: Int,
        activeSemester: Semester? = null,
        attendances: List<Attendance> = emptyList(),
        holidays: List<Holiday> = emptyList()
    ) = synchronized(scheduleLock) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val extraIds = classes.map { classAlarmId(it.id) } + attendances.map { shiftedClassAlarmId(it.id) }
        cancelAllTrackedAndExtra(context, prefs, TRACKED_CLASS_IDS, extraIds)

        val now = LocalDateTime.now()
        pruneStaleFiredPrefs(prefs, now.toLocalDate())

        if (!enabled || activeSemester == null) return@synchronized
        if (isSemesterEndedOn(now.toLocalDate(), activeSemester)) return@synchronized

        val zone = ZoneId.systemDefault()
        val courseMap = courses.associateBy { it.id }
        val scheduledIds = mutableSetOf<Int>()
        val today = now.toLocalDate()

        classes.forEach { session ->
            try {
                val rawFired = prefs.getString("last_fired_occ_${session.id}", null)
                val firedDate = rawFired?.substringBefore('|')?.let(::parseIsoDate)
                val firedStartMin = rawFired?.substringAfter('|', "")?.takeIf { it.isNotEmpty() }
                    ?.let(::parseTimeToMinutes)
                val currentStartMin = parseTimeToMinutes(session.startTime)
                // If user moved today's class start strictly later than the already-fired occurrence, allow re-fire.
                val movedLaterToday = firedDate == today &&
                    firedStartMin != null &&
                    currentStartMin != null &&
                    currentStartMin > firedStartMin
                val firedMinDate = if (movedLaterToday) null else firedDate?.plusDays(1)

                val plan = computeNextClassTrigger(
                    session = session,
                    course = courseMap[session.courseId],
                    activeSemester = activeSemester,
                    attendances = attendances,
                    holidays = holidays,
                    bufferMinutes = bufferMinutes,
                    now = now,
                    minOccurrenceDate = firedMinDate
                ) ?: return@forEach

                val timeInMillis = plan.fireDateTime.atZone(zone).toInstant().toEpochMilli()
                scheduleExactAlarm(
                    context = context,
                    id = plan.alarmId,
                    title = plan.title,
                    message = plan.message,
                    timeInMillis = timeInMillis,
                    courseId = plan.courseId,
                    classId = plan.sessionId,
                    isRecurring = plan.isRecurring,
                    extraType = "class",
                    occurrenceDate = plan.occurrenceDate.toString(),
                    isShiftedOccurrence = false,
                    scheduledStartTime = plan.scheduledStartTime
                )
                scheduledIds += plan.alarmId
            } catch (e: Exception) {
                Log.e(TAG, "Failed to schedule alarm for session ${session.id}", e)
            }
        }

        computeShiftedClassTriggers(
            classes = classes,
            courses = courses,
            activeSemester = activeSemester,
            attendances = attendances,
            holidays = holidays,
            bufferMinutes = bufferMinutes,
            now = now
        ).forEach { plan ->
            val shiftKey = "last_fired_shift_${plan.sessionId}_${plan.occurrenceDate}"
            if (prefs.getBoolean(shiftKey, false) && !plan.fireDateTime.isAfter(now.plusSeconds(10))) {
                return@forEach
            }
            val timeInMillis = plan.fireDateTime.atZone(zone).toInstant().toEpochMilli()
            scheduleExactAlarm(
                context = context,
                id = plan.alarmId,
                title = plan.title,
                message = plan.message,
                timeInMillis = timeInMillis,
                courseId = plan.courseId,
                classId = plan.sessionId,
                isRecurring = false,
                extraType = "class",
                occurrenceDate = plan.occurrenceDate.toString(),
                isShiftedOccurrence = true,
                scheduledStartTime = plan.scheduledStartTime
            )
            scheduledIds += plan.alarmId
        }

        saveTrackedIds(prefs, TRACKED_CLASS_IDS, scheduledIds)
    }

    internal fun markClassOccurrenceFired(
        context: Context,
        classId: String,
        occurrenceDate: String,
        isShifted: Boolean,
        scheduledStartTime: String? = null
    ) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (isShifted) {
            prefs.edit().putBoolean("last_fired_shift_${classId}_$occurrenceDate", true).apply()
        } else {
            val value = if (!scheduledStartTime.isNullOrBlank()) {
                "$occurrenceDate|$scheduledStartTime"
            } else {
                occurrenceDate
            }
            prefs.edit().putString("last_fired_occ_$classId", value).apply()
        }
    }

    internal fun digestNotificationId(): Int = DAILY_DIGEST_ID

    internal fun parseDayOfWeek(day: String): DayOfWeek? = when {
        day.startsWith("MON", ignoreCase = true) -> DayOfWeek.MONDAY
        day.startsWith("TUE", ignoreCase = true) -> DayOfWeek.TUESDAY
        day.startsWith("WED", ignoreCase = true) -> DayOfWeek.WEDNESDAY
        day.startsWith("THU", ignoreCase = true) -> DayOfWeek.THURSDAY
        day.startsWith("FRI", ignoreCase = true) -> DayOfWeek.FRIDAY
        day.startsWith("SAT", ignoreCase = true) -> DayOfWeek.SATURDAY
        day.startsWith("SUN", ignoreCase = true) -> DayOfWeek.SUNDAY
        else -> null
    }

    internal fun parseLocalTime(timeStr: String): LocalTime? = TimeParser.parseLocalTimeOrNull(timeStr)

    private fun parseTimeToMinutes(timeStr: String): Int? = TimeParser.parseMinutesOrNull(timeStr)

    private data class ClassTimeRange(val startMinute: Int, val endMinute: Int)

    private fun mergeClassRanges(ranges: List<ClassTimeRange>): List<ClassTimeRange> {
        if (ranges.isEmpty()) return emptyList()
        val sorted = ranges.sortedBy { it.startMinute }
        val merged = mutableListOf<ClassTimeRange>()
        var current = sorted[0]
        for (i in 1 until sorted.size) {
            val next = sorted[i]
            if (next.startMinute <= current.endMinute) {
                current = ClassTimeRange(current.startMinute, maxOf(current.endMinute, next.endMinute))
            } else {
                merged.add(current)
                current = next
            }
        }
        merged.add(current)
        return merged
    }

    fun scheduleStudyModeAlarms(
        context: Context,
        classes: List<ClassSession>,
        enabled: Boolean,
        activeSemester: Semester? = null,
        holidays: List<Holiday> = emptyList(),
        attendances: List<Attendance> = emptyList()
    ) = synchronized(scheduleLock) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        // Cancel only previously tracked study-mode IDs rather than probing 686 static slots on every DB update.
        cancelAllTrackedAndExtra(context, prefs, TRACKED_STUDY_IDS)

        val now = LocalDateTime.now()
        if (!enabled || activeSemester == null || isSemesterEndedOn(now.toLocalDate(), activeSemester)) {
            restoreSavedRingerIfNeeded(context, prefs)
            return@synchronized
        }

        val dndBufferMins = prefs.getInt("dnd_buffer_minutes", 5)
        val (anyClassActiveNow, triggers) = computeStudyModeBlockTriggers(
            classes = classes,
            activeSemester = activeSemester,
            holidays = holidays,
            dndBufferMinutes = dndBufferMins,
            now = now,
            attendances = attendances
        )

        val zone = ZoneId.systemDefault()
        val scheduledIds = mutableSetOf<Int>()
        triggers.forEach { t ->
            val ms = t.fireDateTime.atZone(zone).toInstant().toEpochMilli()
            scheduleStudyModeActionAlarm(context, t.alarmId, t.action, ms)
            scheduledIds += t.alarmId
        }
        saveTrackedIds(prefs, TRACKED_STUDY_IDS, scheduledIds)

        if (anyClassActiveNow) {
            applyStudyModeRinger(context, prefs)
        }
    }

    internal fun restoreSavedRingerIfNeeded(context: Context, prefs: SharedPreferences) {
        try {
            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
            val hasDndPermission = notificationManager.isNotificationPolicyAccessGranted
            if (hasDndPermission) {
                val saved = prefs.getInt("saved_ringer_mode", -1)
                if (saved != -1) {
                    val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                    audioManager.setRingerMode(saved)
                    prefs.edit().putInt("saved_ringer_mode", -1).apply()
                    Log.d(TAG, "Restored ringer mode: $saved")
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to restore ringer mode", e)
        }
    }

    private fun applyStudyModeRinger(context: Context, prefs: SharedPreferences) {
        try {
            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
            val hasDndPermission = notificationManager.isNotificationPolicyAccessGranted
            if (hasDndPermission) {
                val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                val targetMode = if (prefs.getString("study_mode_type", "vibrate") == "mute") {
                    AudioManager.RINGER_MODE_SILENT
                } else {
                    AudioManager.RINGER_MODE_VIBRATE
                }
                val current = audioManager.ringerMode
                val savedRinger = prefs.getInt("saved_ringer_mode", -1)
                if (savedRinger == -1) {
                    prefs.edit().putInt("saved_ringer_mode", current).apply()
                }
                if (current != targetMode) {
                    audioManager.setRingerMode(targetMode)
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to immediately mute active class", e)
        }
    }

    fun rescheduleAllTaskReminders(
        context: Context,
        tasks: List<Task>,
        courses: List<Course>,
        enabled: Boolean,
        bufferMinutes: Int,
        activeSemester: Semester? = null
    ) = synchronized(scheduleLock) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        cancelAllTrackedAndExtra(context, prefs, TRACKED_TASK_IDS, tasks.map { taskAlarmId(it.id) })

        if (!enabled) return@synchronized

        val now = LocalDateTime.now()
        val zone = ZoneId.systemDefault()
        val plans = computeTaskReminderTriggers(tasks, courses, activeSemester, enabled, bufferMinutes, now)
        val scheduledIds = mutableSetOf<Int>()

        plans.forEach { plan ->
            val timeInMillis = plan.fireDateTime.atZone(zone).toInstant().toEpochMilli()
            scheduleExactAlarm(
                context = context,
                id = plan.alarmId,
                title = plan.title,
                message = plan.message,
                timeInMillis = timeInMillis,
                isRecurring = false,
                extraType = "task",
                taskId = plan.taskId
            )
            scheduledIds += plan.alarmId
        }
        saveTrackedIds(prefs, TRACKED_TASK_IDS, scheduledIds)
    }

    internal fun parseExamTime(timeStr: String): LocalTime? = TimeParser.parseLocalTimeOrNull(timeStr)

    fun rescheduleAllExamReminders(
        context: Context,
        exams: List<Exam>,
        courses: List<Course>,
        enabled: Boolean = true,
        activeSemester: Semester? = null
    ) = synchronized(scheduleLock) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        cancelAllTrackedAndExtra(context, prefs, TRACKED_EXAM_IDS, exams.map { examAlarmId(it.id) })

        if (!enabled || activeSemester == null) return@synchronized

        val now = LocalDateTime.now()
        val zone = ZoneId.systemDefault()
        val plans = computeExamReminderTriggers(exams, courses, activeSemester, enabled, now)
        val scheduledIds = mutableSetOf<Int>()

        plans.forEach { plan ->
            val timeInMillis = plan.fireDateTime.atZone(zone).toInstant().toEpochMilli()
            scheduleExactAlarm(
                context = context,
                id = plan.alarmId,
                title = plan.title,
                message = plan.message,
                timeInMillis = timeInMillis,
                courseId = plan.courseId,
                isRecurring = false,
                extraType = "exam",
                examId = plan.examId
            )
            scheduledIds += plan.alarmId
        }
        saveTrackedIds(prefs, TRACKED_EXAM_IDS, scheduledIds)
    }

    fun cancelClassSessionAlarm(context: Context, sessionId: String) {
        cancelReminder(context, classAlarmId(sessionId))
        cancelStudyModeAlarm(context, studyMuteId(sessionId))
        cancelStudyModeAlarm(context, studyUnmuteId(sessionId))
        cancelReminder(context, liveClassStartId(sessionId), NotificationHelper.ACTION_UPDATE_LIVE_CLASS)
        cancelReminder(context, liveClassEndId(sessionId), NotificationHelper.ACTION_UPDATE_LIVE_CLASS)
        // Note: Block-merged study mode alarms are recomputed and pruned by scheduleStudyModeAlarms()
        // via tracked IDs whenever MainApplication observes activeClassesFlow changes.
    }

    fun cancelTaskAlarm(context: Context, taskId: String) {
        cancelReminder(context, taskAlarmId(taskId))
    }

    fun cancelExamAlarm(context: Context, examId: Long) {
        cancelReminder(context, examAlarmId(examId))
    }

    internal fun computeNextDigestTrigger(
        enabled: Boolean,
        targetTime: LocalTime,
        activeSemester: Semester?,
        now: LocalDateTime = LocalDateTime.now()
    ): LocalDateTime? {
        if (!enabled || activeSemester == null) return null
        val today = now.toLocalDate()
        if (isSemesterEndedOn(today, activeSemester)) return null

        val semStart = parseIsoDate(activeSemester.startDate)
        val semEnd = parseIsoDate(activeSemester.endDate)

        var targetDate = if (now.toLocalTime().isBefore(targetTime)) today else today.plusDays(1)
        if (semStart != null && targetDate.isBefore(semStart)) {
            targetDate = semStart
        }
        if (semEnd != null && targetDate.isAfter(semEnd)) {
            return null
        }
        return targetDate.atTime(targetTime)
    }

    fun scheduleDailyDigest(
        context: Context,
        enabled: Boolean,
        digestTime: String? = null,
        activeSemester: Semester? = null
    ) = synchronized(scheduleLock) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, NotificationReceiver::class.java).apply {
            putExtra("daily_digest", true)
        }
        val pi = PendingIntent.getBroadcast(
            context, DAILY_DIGEST_ID, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val timeString = digestTime ?: prefs.getString("morning_digest_time", "07:30") ?: "07:30"
        val parsedTime = parseLocalTime(timeString) ?: LocalTime.of(7, 30)

        val nextDt = computeNextDigestTrigger(enabled, parsedTime, activeSemester, LocalDateTime.now())
        if (nextDt == null) {
            alarmManager.cancel(pi)
            return@synchronized
        }

        val triggerMillis = nextDt.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms()) {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pi)
            } else {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pi)
            }
        } catch (e: SecurityException) {
            Log.w(TAG, "Exact alarm denied for daily digest; falling back to inexact alarm", e)
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pi)
        } catch (e: Exception) {
            Log.w(TAG, "Failed to schedule daily digest alarm", e)
        }
    }
}
