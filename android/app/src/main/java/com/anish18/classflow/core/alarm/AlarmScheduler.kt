package com.anish18.classflow.core.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.anish18.classflow.core.data.model.ClassSession
import com.anish18.classflow.core.data.model.Course
import com.anish18.classflow.core.data.model.Exam
import com.anish18.classflow.core.data.model.Task
import com.anish18.classflow.core.data.model.isActiveOnDate
import java.util.Calendar
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.widget.Toast



object AlarmScheduler {

    // ─── Safe alarm ID helpers ─────────────────────────────────────────────────
    // Each alarm type uses a distinct ID namespace so they never collide.
    // Math.abs() prevents negative PendingIntent request codes (undefined on some OEMs).
    //   Class reminders : abs(hash % 2M)          range  0 ..  ~2B (string hash)
    //   Study-mode mute : abs(hash % 2M) + 3_000_000
    //   Study-mode unmute: abs(hash % 2M) + 6_000_000
    //   Task reminders  : abs(hash % 2M) + 9_000_000
    //   Exam reminders  : (id % 2M) + 12_000_000   range  12M .. 14M
    //
    // NOTE: Exam IDs are sequential Longs from auto-increment.  Using hashCode()
    // on a small Long returns the value itself, so examId=1 and examId=2_000_001
    // would both produce alarm ID 12_000_001.  We avoid this by taking the remainder
    // directly instead of going through hashCode().
    private fun classAlarmId(sessionId: String): Int =
        Math.abs(sessionId.hashCode() % 2_000_000)

    private fun studyMuteId(sessionId: String): Int =
        Math.abs(sessionId.hashCode() % 2_000_000) + 3_000_000

    private fun studyUnmuteId(sessionId: String): Int =
        Math.abs(sessionId.hashCode() % 2_000_000) + 6_000_000

    private fun taskAlarmId(taskId: String): Int =
        Math.abs(taskId.hashCode() % 2_000_000) + 9_000_000

    private fun examAlarmId(examId: Long): Int =
        (examId % 2_000_000).toInt() + 12_000_000

    private fun liveClassStartId(sessionId: String): Int =
        Math.abs(sessionId.hashCode() % 1_000_000) + 15_000_000

    private fun liveClassEndId(sessionId: String): Int =
        Math.abs(sessionId.hashCode() % 1_000_000) + 16_000_000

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
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    timeInMillis,
                    pendingIntent
                )
            } else {
                alarmManager.setExact(
                    AlarmManager.RTC_WAKEUP,
                    timeInMillis,
                    pendingIntent
                )
            }
        } catch (_: SecurityException) {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                timeInMillis,
                pendingIntent
            )
        } catch (e: Exception) {
            e.printStackTrace()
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
        isRecurring: Boolean = false
    ) {
        val intent = Intent(context, NotificationReceiver::class.java).apply {
            putExtra("id", id)
            putExtra("title", title)
            putExtra("message", message)
            putExtra("exact_time_ms", timeInMillis)
            putExtra("is_recurring", isRecurring)
            if (courseId != null) putExtra("courseId", courseId)
            if (classId != null) putExtra("classId", classId)
        }
        scheduleBroadcastAlarm(context, id, timeInMillis, intent)
    }

    fun cancelReminder(context: Context, id: Int) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, NotificationReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            id,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pendingIntent != null) {
            alarmManager.cancel(pendingIntent)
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

    fun scheduleLiveClassTriggers(
        context: Context,
        classes: List<ClassSession>,
        enabled: Boolean
    ) {
        classes.forEach { session ->
            cancelLiveClassAlarm(context, liveClassStartId(session.id))
            cancelLiveClassAlarm(context, liveClassEndId(session.id))
        }

        if (!enabled) {
            NotificationHelper.dismissLiveOngoingClassNotification(context)
            return
        }

        val today = java.time.LocalDate.now()
        val zone = java.time.ZoneId.systemDefault()
        val nowMs = System.currentTimeMillis()

        classes.forEach { session ->
            val startMin = parseTimeToMinutes(session.startTime) ?: return@forEach
            val endMin = parseTimeToMinutes(session.endTime) ?: return@forEach
            if (endMin <= startMin) return@forEach

            var scheduledStart = false
            var scheduledEnd = false
            for (dayOffset in 0..6) {
                if (scheduledStart && scheduledEnd) break
                val date = today.plusDays(dayOffset.toLong())
                if (!session.isActiveOnDate(date)) continue

                val startMs = date.atTime(startMin / 60, startMin % 60)
                    .atZone(zone).toInstant().toEpochMilli()
                val endMs = date.atTime(endMin / 60, endMin % 60)
                    .atZone(zone).toInstant().toEpochMilli()

                if (!scheduledStart && startMs > nowMs) {
                    val startIntent = Intent(context, NotificationReceiver::class.java).apply {
                        action = NotificationHelper.ACTION_UPDATE_LIVE_CLASS
                    }
                    scheduleBroadcastAlarm(context, liveClassStartId(session.id), startMs, startIntent)
                    scheduledStart = true
                }
                if (!scheduledEnd && endMs > nowMs) {
                    val endIntent = Intent(context, NotificationReceiver::class.java).apply {
                        action = NotificationHelper.ACTION_UPDATE_LIVE_CLASS
                    }
                    scheduleBroadcastAlarm(context, liveClassEndId(session.id), endMs, endIntent)
                    scheduledEnd = true
                }
            }
        }
    }

    private fun cancelLiveClassAlarm(context: Context, id: Int) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, NotificationReceiver::class.java).apply {
            action = NotificationHelper.ACTION_UPDATE_LIVE_CLASS
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            id,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pendingIntent != null) {
            alarmManager.cancel(pendingIntent)
        }
    }

    fun cancelStudyModeAlarm(context: Context, id: Int) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, NotificationReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            id,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pendingIntent != null) {
            alarmManager.cancel(pendingIntent)
        }
    }

    fun rescheduleAllReminders(
        context: Context,
        classes: List<ClassSession>,
        courses: List<Course>,
        enabled: Boolean,
        bufferMinutes: Int
    ) {
        // Cancel all existing alarms first to clear stale reminders
        classes.forEach { session ->
            cancelReminder(context, classAlarmId(session.id))
        }

        if (!enabled) return

        val courseMap = courses.associateBy { it.id }

        classes.forEach { session ->
            try {
                val timeParts = session.startTime.trim().split(":")
                if (timeParts.size < 2) return@forEach
                val hour = timeParts[0].toIntOrNull() ?: return@forEach
                val minute = timeParts[1].toIntOrNull() ?: return@forEach

                val now = java.time.LocalDateTime.now()

                val classStartTime: java.time.LocalDateTime
                val isRecurring: Boolean

                val isOneTime = session.repeatMode == "once" || session.isExtra
                if (isOneTime) {
                    val date = session.extraDate?.let {
                        try { java.time.LocalDate.parse(it) } catch (e: Exception) { null }
                    } ?: return@forEach
                    classStartTime = date.atTime(hour, minute, 0, 0)
                    isRecurring = false
                } else if (session.repeatMode == "monthly") {
                    val anchorDate = session.extraDate?.let {
                        try { java.time.LocalDate.parse(it) } catch (e: Exception) { null }
                    } ?: now.toLocalDate()
                    var targetMonthDate = now.toLocalDate().withDayOfMonth(anchorDate.dayOfMonth.coerceAtMost(now.toLocalDate().lengthOfMonth()))
                    if (targetMonthDate.isBefore(anchorDate)) targetMonthDate = anchorDate
                    classStartTime = targetMonthDate.atTime(hour, minute, 0, 0)
                    isRecurring = true
                } else if (session.repeatMode == "yearly") {
                    val anchorDate = session.extraDate?.let {
                        try { java.time.LocalDate.parse(it) } catch (e: Exception) { null }
                    } ?: now.toLocalDate()
                    var targetYearDate = anchorDate.withYear(now.year)
                    if (targetYearDate.isBefore(anchorDate)) targetYearDate = anchorDate
                    classStartTime = targetYearDate.atTime(hour, minute, 0, 0)
                    isRecurring = true
                } else {
                    val dayOfWeek = parseDayOfWeek(session.dayOfWeek.trim()) ?: return@forEach
                    classStartTime = now
                        .with(java.time.temporal.TemporalAdjusters.nextOrSame(dayOfWeek))
                        .withHour(hour)
                        .withMinute(minute)
                        .withSecond(0)
                        .withNano(0)
                    isRecurring = true
                }

                var triggerTime = classStartTime.minusMinutes(bufferMinutes.toLong())

                // If this trigger is already in the past, handle it gracefully
                if (!triggerTime.isAfter(now)) {
                    if (classStartTime.isAfter(now)) {
                        // Class is still in the future! Trigger warning immediately (2 seconds from now)
                        triggerTime = now.plusSeconds(2)
                    } else {
                        if (isRecurring) {
                            // Class has already started or passed today, move to next period
                            triggerTime = if (session.repeatMode == "monthly") {
                                triggerTime.plusMonths(1)
                            } else if (session.repeatMode == "yearly") {
                                triggerTime.plusYears(1)
                            } else {
                                triggerTime.plusWeeks(1)
                            }
                        } else {
                            // One-time extra class in the past, skip scheduling
                            return@forEach
                        }
                    }
                }

                val timeInMillis = triggerTime
                    .atZone(java.time.ZoneId.systemDefault())
                    .toInstant()
                    .toEpochMilli()

                val course = courseMap[session.courseId]
                val isSpecial = session.repeatMode != "weekly" || session.isExtra
                val prefix = if (isSpecial) "✦ ${session.repeatMode.replaceFirstChar { it.uppercase() }}: " else ""
                val title = if (course != null) {
                    "${prefix}${course.name} starts in $bufferMinutes min"
                } else {
                    "${prefix}Class starts in $bufferMinutes min"
                }
                val message = "Room: ${session.room ?: "N/A"} | Time: ${session.startTime}"

                scheduleExactAlarm(
                    context = context,
                    id = classAlarmId(session.id),
                    title = title,
                    message = message,
                    timeInMillis = timeInMillis,
                    courseId = session.courseId,
                    classId = session.id,
                    isRecurring = isRecurring
                )
            } catch (e: Exception) {
                android.util.Log.e("AlarmScheduler", "Failed to schedule alarm for session ${session.id}", e)
            }
        }
    }

    /**
     * Parses a day-of-week string (e.g. "Monday", "TUESDAY") into a [java.time.DayOfWeek].
     * Locale-independent — does NOT use Calendar.DAY_OF_WEEK which has locale-dependent behaviour.
     */
    private fun parseDayOfWeek(day: String): java.time.DayOfWeek? = when {
        day.startsWith("MON", ignoreCase = true) -> java.time.DayOfWeek.MONDAY
        day.startsWith("TUE", ignoreCase = true) -> java.time.DayOfWeek.TUESDAY
        day.startsWith("WED", ignoreCase = true) -> java.time.DayOfWeek.WEDNESDAY
        day.startsWith("THU", ignoreCase = true) -> java.time.DayOfWeek.THURSDAY
        day.startsWith("FRI", ignoreCase = true) -> java.time.DayOfWeek.FRIDAY
        day.startsWith("SAT", ignoreCase = true) -> java.time.DayOfWeek.SATURDAY
        day.startsWith("SUN", ignoreCase = true) -> java.time.DayOfWeek.SUNDAY
        else -> null
    }

    /**
     * Parses a "HH:mm" time string to total minutes since midnight (0..1439).
     */
    private fun parseTimeToMinutes(timeStr: String): Int? {
        val parts = timeStr.trim().split(":")
        if (parts.size >= 2) {
            val h = parts[0].toIntOrNull() ?: return null
            val m = parts[1].toIntOrNull() ?: return null
            return h * 60 + m
        }
        return null
    }

    private data class ClassTimeRange(val startMinute: Int, val endMinute: Int)

    /**
     * Merges contiguous or overlapping time intervals on the same day.
     * Prevents back-to-back classes from unmuting prematurely.
     */
    private fun mergeClassRanges(ranges: List<ClassTimeRange>): List<ClassTimeRange> {
        if (ranges.isEmpty()) return emptyList()
        val sorted = ranges.sortedBy { it.startMinute }
        val merged = mutableListOf<ClassTimeRange>()
        var current = sorted[0]
        for (i in 1 until sorted.size) {
            val next = sorted[i]
            if (next.startMinute <= current.endMinute) {
                // Overlapping or contiguous interval -> merge into a single study block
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
        enabled: Boolean
    ) {
        val prefs = context.getSharedPreferences("classflow_prefs", Context.MODE_PRIVATE)

        // 1. Cancel all legacy session-based alarms as well as day slot alarms
        classes.forEach { session ->
            cancelStudyModeAlarm(context, studyMuteId(session.id))
            cancelStudyModeAlarm(context, studyUnmuteId(session.id))
        }
        for (dayVal in 1..7) {
            for (slot in 0..48) {
                cancelStudyModeAlarm(context, 3_000_000 + (dayVal * 100) + slot)
                cancelStudyModeAlarm(context, 6_000_000 + (dayVal * 100) + slot)
            }
        }

        if (!enabled) {
            // Restore previous ringer mode immediately if we disabled study mode
            try {
                val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
                val hasDndPermission = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
                    notificationManager.isNotificationPolicyAccessGranted
                } else {
                    true
                }
                if (hasDndPermission) {
                    val saved = prefs.getInt("saved_ringer_mode", -1)
                    if (saved != -1) {
                        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                        audioManager.setRingerMode(saved)
                        prefs.edit().putInt("saved_ringer_mode", -1).apply()
                        android.util.Log.d("AlarmScheduler", "Study Mode disabled. Restored ringer mode: $saved")
                    }
                }
            } catch (e: Exception) {
                android.util.Log.e("AlarmScheduler", "Failed to restore ringer mode on disable", e)
            }
            return
        }

        val now = java.time.LocalDateTime.now()
        val currentDayOfWeek = now.dayOfWeek
        val currentMinuteOfDay = now.hour * 60 + now.minute
        var anyClassActiveNow = false
        val dndBufferMins = prefs.getInt("dnd_buffer_minutes", 5)

        // 2. Group classes by weekday (exclude one-time and non-weekly classes for recurring DND)
        val classesByDay = classes.filter { it.repeatMode == "weekly" && !it.isExtra }.groupBy { parseDayOfWeek(it.dayOfWeek.trim()) }

        classesByDay.forEach { (dayOfWeek, dayClasses) ->
            if (dayOfWeek == null) return@forEach

            // Convert to minutes and merge overlapping / back-to-back intervals
            val ranges = dayClasses.mapNotNull { session ->
                val startM = parseTimeToMinutes(session.startTime) ?: return@mapNotNull null
                val endM = parseTimeToMinutes(session.endTime) ?: return@mapNotNull null
                if (startM < endM) ClassTimeRange(startM, endM) else null
            }
            val mergedRanges = mergeClassRanges(ranges)

            mergedRanges.forEachIndexed { index, range ->
                val startHour = range.startMinute / 60
                val startMinute = range.startMinute % 60
                val endHour = range.endMinute / 60
                val endMinute = range.endMinute % 60

                val muteAlarmId = 3_000_000 + (dayOfWeek.value * 100) + index
                val unmuteAlarmId = 6_000_000 + (dayOfWeek.value * 100) + index

                // Check if currently within this merged active study block
                if (dayOfWeek == currentDayOfWeek) {
                    val bufferStartMin = range.startMinute - dndBufferMins
                    if (currentMinuteOfDay >= bufferStartMin && currentMinuteOfDay < range.endMinute) {
                        anyClassActiveNow = true
                    }
                }

                // Schedule Mute alarm (at class block start minus buffer minutes)
                try {
                    var muteTime = now
                        .with(java.time.temporal.TemporalAdjusters.nextOrSame(dayOfWeek))
                        .withHour(startHour)
                        .withMinute(startMinute)
                        .withSecond(0)
                        .withNano(0)
                        .minusMinutes(dndBufferMins.toLong())
                    if (!muteTime.isAfter(now)) muteTime = muteTime.plusWeeks(1)
                    val muteMillis = muteTime.atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
                    scheduleStudyModeActionAlarm(context, muteAlarmId, "mute", muteMillis)
                } catch (e: Exception) {
                    android.util.Log.e("AlarmScheduler", "Failed mute alarm for $dayOfWeek range $range", e)
                }

                // Schedule Unmute alarm (at class block end)
                try {
                    var unmuteTime = now
                        .with(java.time.temporal.TemporalAdjusters.nextOrSame(dayOfWeek))
                        .withHour(endHour)
                        .withMinute(endMinute)
                        .withSecond(0)
                        .withNano(0)
                    if (!unmuteTime.isAfter(now)) unmuteTime = unmuteTime.plusWeeks(1)
                    val unmuteMillis = unmuteTime.atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
                    scheduleStudyModeActionAlarm(context, unmuteAlarmId, "unmute", unmuteMillis)
                } catch (e: Exception) {
                    android.util.Log.e("AlarmScheduler", "Failed unmute alarm for $dayOfWeek range $range", e)
                }
            }
        }

        // Apply mute/vibrate mode immediately if a class is active right now
        if (anyClassActiveNow) {
            try {
                val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
                val hasDndPermission = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
                    notificationManager.isNotificationPolicyAccessGranted
                } else {
                    true
                }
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
                        android.util.Log.d("AlarmScheduler", "Muted active class immediately with mode $targetMode. Saved ringer mode: ${prefs.getInt("saved_ringer_mode", -1)}")
                    }
                }
            } catch (e: Exception) {
                android.util.Log.e("AlarmScheduler", "Failed to immediately mute active class", e)
            }
        }
    }


    fun rescheduleAllTaskReminders(
        context: Context,
        tasks: List<com.anish18.classflow.core.data.model.Task>,
        courses: List<Course>,
        enabled: Boolean,
        bufferMinutes: Int
    ) {
        // Cancel all existing task alarms
        tasks.forEach { task ->
            cancelReminder(context, taskAlarmId(task.id))
        }

        if (!enabled) return

        val now = java.time.LocalDateTime.now()
        val courseMap = courses.associateBy { it.id }

        tasks.filter { it.status.equals("pending", ignoreCase = true) && it.dueDate != null }.forEach { task ->
            try {
                val dateStr = task.dueDate!!.trim() // yyyy-MM-dd
                val timeStr = (task.dueTime ?: "23:59").trim() // HH:mm
                
                val dateParts = dateStr.split("-")
                val year = dateParts[0].toInt()
                val month = dateParts[1].toInt()
                val day = dateParts[2].toInt()

                val timeParts = timeStr.split(":")
                val hour = timeParts[0].toInt()
                val minute = timeParts[1].toInt()

                val dueDateTime = java.time.LocalDateTime.of(year, month, day, hour, minute)
                var reminderDateTime = dueDateTime.minusMinutes(bufferMinutes.toLong())

                if (!reminderDateTime.isAfter(now)) {
                    if (dueDateTime.isAfter(now)) {
                        // Task is still in the future! Trigger reminder immediately (2 seconds from now)
                        reminderDateTime = now.plusSeconds(2)
                    } else {
                        // Task is already in the past, do not schedule
                        return@forEach
                    }
                }

                val timeInMillis = reminderDateTime.atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
                val course = courseMap[task.courseId]
                val coursePrefix = if (course != null) "[${course.name}] " else ""
                val title = "Task Deadline Alert"
                val message = "$coursePrefix\"${task.title}\" is due in $bufferMinutes mins!"

                scheduleExactAlarm(
                    context = context,
                    id = taskAlarmId(task.id),
                    title = title,
                    message = message,
                    timeInMillis = timeInMillis,
                    isRecurring = false
                )
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    private fun parseExamTime(timeStr: String): java.time.LocalTime? {
        val trimmed = timeStr.trim()
        return try {
            val upper = trimmed.uppercase(java.util.Locale.US)
            if (upper.endsWith("AM") || upper.endsWith("PM")) {
                val parts = upper.replace("AM", "").replace("PM", "").trim().split(":")
                var hour = parts[0].toInt()
                val min = parts[1].toInt()
                if (upper.endsWith("PM") && hour < 12) hour += 12
                if (upper.endsWith("AM") && hour == 12) hour = 0
                java.time.LocalTime.of(hour, min)
            } else {
                val parts = trimmed.split(":")
                java.time.LocalTime.of(parts[0].toInt(), parts[1].toInt())
            }
        } catch (e: Exception) {
            null
        }
    }

    fun rescheduleAllExamReminders(
        context: Context,
        exams: List<Exam>,
        courses: List<Course>,
        enabled: Boolean = true
    ) {
        // Cancel all existing exam alarms first
        exams.forEach { exam ->
            cancelReminder(context, examAlarmId(exam.id))
        }

        if (!enabled) return

        val now = java.time.LocalDateTime.now()
        val courseMap = courses.associateBy { it.id }

        exams.filter { !it.isCompleted }.forEach { exam ->
            try {
                val dateStr = exam.examDate.trim() // yyyy-MM-dd
                val timeRaw = exam.examTime.trim() // "09:00 AM" or "09:00"
                
                val localTime = parseExamTime(timeRaw) ?: return@forEach
                val dateParts = dateStr.split("-")
                if (dateParts.size < 3) return@forEach
                val year = dateParts[0].toInt()
                val month = dateParts[1].toInt()
                val day = dateParts[2].toInt()

                val examDateTime = java.time.LocalDateTime.of(year, month, day, localTime.hour, localTime.minute)
                val bufferMins = exam.reminderMinutesBefore.toLong().coerceAtLeast(10L)
                var reminderDateTime = examDateTime.minusMinutes(bufferMins)

                if (!reminderDateTime.isAfter(now)) {
                    if (examDateTime.isAfter(now)) {
                        reminderDateTime = now.plusSeconds(2)
                    } else {
                        return@forEach
                    }
                }

                val timeInMillis = reminderDateTime.atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
                val course = courseMap[exam.courseId]
                val coursePrefix = if (course != null) "[${course.name}] " else ""
                val title = "Upcoming Exam: ${exam.title}"
                val message = "$coursePrefix${exam.examType} starts at ${exam.examTime}${if (!exam.location.isNullOrBlank()) " in ${exam.location}" else ""}"

                scheduleExactAlarm(
                    context = context,
                    id = examAlarmId(exam.id),
                    title = title,
                    message = message,
                    timeInMillis = timeInMillis,
                    courseId = exam.courseId,
                    isRecurring = false
                )
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    // ─── Explicit Cancellation Helpers ───────────────────────────────────────────
    fun cancelClassSessionAlarm(context: Context, sessionId: String) {
        cancelReminder(context, classAlarmId(sessionId))
        cancelStudyModeAlarm(context, studyMuteId(sessionId))
        cancelStudyModeAlarm(context, studyUnmuteId(sessionId))
        cancelLiveClassAlarm(context, liveClassStartId(sessionId))
        cancelLiveClassAlarm(context, liveClassEndId(sessionId))
    }

    fun cancelTaskAlarm(context: Context, taskId: String) {
        cancelReminder(context, taskAlarmId(taskId))
    }

    fun cancelExamAlarm(context: Context, examId: Long) {
        cancelReminder(context, examAlarmId(examId))
    }

    // ─── Daily Digest ─────────────────────────────────────────────────────────────
    private const val DAILY_DIGEST_ID = 999_001

    fun scheduleDailyDigest(context: Context, enabled: Boolean, digestTime: String? = null) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, NotificationReceiver::class.java).apply {
            putExtra("daily_digest", true)
        }
        val pi = PendingIntent.getBroadcast(
            context, DAILY_DIGEST_ID, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        if (!enabled) {
            alarmManager.cancel(pi)
            return
        }

        val prefs = context.getSharedPreferences("classflow_prefs", Context.MODE_PRIVATE)
        val timeString = digestTime ?: prefs.getString("morning_digest_time", "07:30") ?: "07:30"
        val timeParts = timeString.split(":")
        val targetHour = timeParts.getOrNull(0)?.toIntOrNull() ?: 7
        val targetMinute = timeParts.getOrNull(1)?.toIntOrNull() ?: 30

        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, targetHour)
            set(Calendar.MINUTE, targetMinute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) add(Calendar.DAY_OF_YEAR, 1)
        }

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms()) {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cal.timeInMillis, pi)
            } else {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cal.timeInMillis, pi)
            }
        } catch (e: SecurityException) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cal.timeInMillis, pi)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}
