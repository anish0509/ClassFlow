package com.anish18.classflow.core.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.util.Log
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.edit
import androidx.glance.appwidget.updateAll
import com.anish18.classflow.core.data.database.TimetableDatabase
import com.anish18.classflow.core.data.model.Attendance
import com.anish18.classflow.core.data.model.AttendanceStatus
import com.anish18.classflow.core.data.model.isActiveOnDate
import com.anish18.classflow.core.data.util.TimeParser
import com.anish18.classflow.core.widgets.ClassesWidget
import com.anish18.classflow.core.widgets.TasksWidget
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Receives alarm broadcasts for class reminders, task reminders, exam reminders,
 * daily digest, study-mode mute/unmute, live class boundary refreshes, midnight widget
 * refreshes, and one-tap actions.
 */
class NotificationReceiver : BroadcastReceiver() {

    companion object {
        private const val TAG = "NotificationReceiver"
        // Shared process-lifetime scope avoids leaking a new CoroutineScope per broadcast.
        private val receiverScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        private val ALLOWED_REMINDER_TYPES = setOf("class", "task", "exam")
    }

    override fun onReceive(context: Context, intent: Intent) {
        val appContext = context.applicationContext

        // ── 0. Midnight Widget Rollover Refresh ───────────────────────────────
        if (intent.action == NotificationHelper.ACTION_MIDNIGHT_WIDGET_REFRESH) {
            val pendingResult = goAsync()
            receiverScope.launch {
                try {
                    ClassesWidget().updateAll(appContext)
                    TasksWidget().updateAll(appContext)
                    AlarmScheduler.scheduleMidnightWidgetRefresh(appContext)
                } catch (e: Exception) {
                    Log.w(TAG, "Failed midnight widget refresh", e)
                } finally {
                    pendingResult.finish()
                }
            }
            return
        }

        // ── 0A. One-Tap Notification Attendance Action ────────────────────────
        if (intent.action == NotificationHelper.ACTION_MARK_ATTENDANCE) {
            val notificationId = intent.getIntExtra(NotificationHelper.EXTRA_NOTIFICATION_ID, 0)
            val classId = intent.getStringExtra(NotificationHelper.EXTRA_CLASS_ID)
            val courseId = intent.getStringExtra(NotificationHelper.EXTRA_COURSE_ID)
            val validatedStatus = AttendanceStatus.fromValue(intent.getStringExtra(NotificationHelper.EXTRA_STATUS))?.value
            if (classId.isNullOrBlank() || validatedStatus == null) {
                Log.w(TAG, "Rejected invalid ACTION_MARK_ATTENDANCE intent")
                return
            }

            val pendingResult = goAsync()
            receiverScope.launch {
                try {
                    val db = TimetableDatabase.getInstance(appContext)
                    val resolvedCourseId = courseId?.takeIf { it.isNotBlank() }
                        ?: db.classSessionDao().getClassById(classId)?.courseId
                    if (resolvedCourseId != null) {
                        val todayStr = intent.getStringExtra(NotificationHelper.EXTRA_OCCURRENCE_DATE)
                            ?.takeIf { it.isNotBlank() }
                            ?: LocalDate.now().toString()
                        val existing = db.attendanceDao().getAttendanceForClassAndDate(classId, todayStr)
                        val preserveSameDayShift = validatedStatus != AttendanceStatus.SHIFTED.value &&
                            existing?.date == todayStr &&
                            existing.shiftedToDate == todayStr
                        val nowStr = Instant.now().toString()
                        val record = existing?.copy(
                            status = validatedStatus,
                            markedAt = nowStr,
                            shiftedToDate = if (preserveSameDayShift) existing.shiftedToDate else null,
                            shiftedStartTime = if (preserveSameDayShift) existing.shiftedStartTime else null,
                            shiftedEndTime = if (preserveSameDayShift) existing.shiftedEndTime else null,
                            shiftedRoom = if (preserveSameDayShift) existing.shiftedRoom else null
                        ) ?: Attendance(
                            id = UUID.randomUUID().toString(),
                            classId = classId,
                            courseId = resolvedCourseId,
                            date = todayStr,
                            status = validatedStatus,
                            markedAt = nowStr
                        )
                        db.attendanceDao().upsertAttendance(record)

                        if (notificationId != 0 && notificationId != NotificationHelper.LIVE_CLASS_NOTIFICATION_ID) {
                            NotificationManagerCompat.from(appContext).cancel(notificationId)
                        }
                        LiveClassNotificationUpdater.update(appContext)
                        // Note: TimetableRepository's debounced InvalidationTracker observer updates Glance widgets
                        // automatically in-process when the `attendance` table changes, preventing double updates.
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Failed one-tap attendance action", e)
                } finally {
                    pendingResult.finish()
                }
            }
            return
        }

        // ── 0B. Live Ongoing Class Boundary Refresh ─────────────────────────
        if (intent.action == NotificationHelper.ACTION_UPDATE_LIVE_CLASS) {
            val pendingResult = goAsync()
            receiverScope.launch {
                try {
                    LiveClassNotificationUpdater.update(appContext)
                    val prefs = appContext.getSharedPreferences("classflow_prefs", Context.MODE_PRIVATE)
                    val liveEnabled = prefs.getBoolean("live_class_notification_enabled", true)
                    val db = TimetableDatabase.getInstance(appContext)
                    val activeSemester = db.semesterDao().getActiveSemester()
                    val classes = if (activeSemester != null) {
                        db.classSessionDao().getClassesBySemester(activeSemester.id)
                    } else {
                        emptyList()
                    }
                    val attendances = db.attendanceDao().getAllAttendance()
                    val holidays = db.holidayDao().getAllHolidays()
                    AlarmScheduler.scheduleLiveClassTriggers(
                        context = appContext,
                        classes = classes,
                        enabled = liveEnabled,
                        activeSemester = activeSemester,
                        attendances = attendances,
                        holidays = holidays
                    )
                } catch (e: Exception) {
                    Log.e(TAG, "Failed refreshing live class notification", e)
                } finally {
                    pendingResult.finish()
                }
            }
            return
        }

        // ── 1. Daily Digest ───────────────────────────────────────────────────
        if (intent.getBooleanExtra("daily_digest", false)) {
            val prefs = appContext.getSharedPreferences("classflow_prefs", Context.MODE_PRIVATE)
            val digestEnabled = prefs.getBoolean("daily_digest_enabled", false)
            val digestTime = prefs.getString("morning_digest_time", "07:30") ?: "07:30"
            if (!digestEnabled) return

            val pendingResult = goAsync()
            receiverScope.launch {
                try {
                    val db = TimetableDatabase.getInstance(appContext)
                    val activeSemester = db.semesterDao().getActiveSemester()
                    val today = LocalDate.now()
                    val todayStr = today.toString()

                    if (activeSemester != null && AlarmScheduler.isDateWithinSemester(today, activeSemester)) {
                        val isHoliday = db.holidayDao().getHolidaysByDate(todayStr).any { it.isAcademic }
                        if (!isHoliday) {
                            val classes = db.classSessionDao().getClassesBySemester(activeSemester.id)
                            val coursesById = db.courseDao().getCoursesBySemester(activeSemester.id).associateBy { it.id }
                            val todayAtts = db.attendanceDao().getAttendanceForDateOrShiftedTo(todayStr)
                            val attByClassToday = todayAtts
                                .filter { it.date == todayStr }
                                .mapNotNull { att -> att.classId?.let { it to att } }
                                .toMap()

                            val activeClassesToday = buildList {
                                classes.forEach { s ->
                                    if (!s.isActiveOnDate(today)) return@forEach
                                    val st = attByClassToday[s.id]?.status
                                    if (!AttendanceStatus.isCancelled(st) &&
                                        !AttendanceStatus.isHoliday(st) &&
                                        !AttendanceStatus.isShifted(st)
                                    ) {
                                        add(s.startTime to (coursesById[s.courseId]?.shortName?.takeIf { it.isNotBlank() } ?: "Class"))
                                    }
                                }
                                todayAtts.forEach { att ->
                                    if (AttendanceStatus.isShifted(att.status) && att.shiftedToDate == todayStr) {
                                        val orig = classes.firstOrNull { it.id == att.classId } ?: return@forEach
                                        val start = att.shiftedStartTime?.takeIf { it.isNotBlank() } ?: orig.startTime
                                        val code = coursesById[orig.courseId]?.shortName?.takeIf { it.isNotBlank() } ?: "Class"
                                        add(start to code)
                                    }
                                }
                            }.sortedWith(
                                compareBy<Pair<String, String>>(
                                    { TimeParser.parseMinutesOrNull(it.first) ?: Int.MAX_VALUE },
                                    { it.first }
                                )
                            )

                            val pendingTasksCount = db.taskDao().getPendingTasks().count { task ->
                                task.courseId == null || coursesById.containsKey(task.courseId)
                            }
                            val firstClass = activeClassesToday.firstOrNull()
                            val firstLabel = firstClass?.let { (start, code) -> "$start ($code)" }
                            val body = buildString {
                                if (activeClassesToday.isNotEmpty()) {
                                    append("${activeClassesToday.size} class${if (activeClassesToday.size == 1) "" else "es"} today starting at $firstLabel")
                                } else {
                                    append("No scheduled classes today")
                                }
                                if (pendingTasksCount > 0) {
                                    append(" • $pendingTasksCount pending task${if (pendingTasksCount == 1) "" else "s"}")
                                }
                            }
                            NotificationHelper.showNotification(
                                context = appContext,
                                id = AlarmScheduler.digestNotificationId(),
                                title = "Good morning! ☀️",
                                message = body,
                                destination = "home"
                            )
                        }
                        AlarmScheduler.scheduleDailyDigest(appContext, true, digestTime, activeSemester)
                    } else {
                        Log.d(TAG, "Skipped daily digest outside active semester bounds")
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Failed daily digest check", e)
                } finally {
                    pendingResult.finish()
                }
            }
            return
        }

        // ── 2. Study-Mode mute / unmute ───────────────────────────────────────
        val studyModeAction = intent.getStringExtra("study_mode_action")
        if (studyModeAction != null) {
            if (studyModeAction != "mute" && studyModeAction != "unmute") {
                Log.w(TAG, "Rejected unknown study_mode_action")
                return
            }
            val prefs = appContext.getSharedPreferences("classflow_prefs", Context.MODE_PRIVATE)
            val isStudyModeEnabled = prefs.getBoolean("study_mode_enabled", false)
            if (!isStudyModeEnabled) {
                AlarmScheduler.restoreSavedRingerIfNeeded(appContext, prefs)
                return
            }

            val pendingResult = goAsync()
            receiverScope.launch {
                try {
                    val db = TimetableDatabase.getInstance(appContext)
                    val activeSemester = db.semesterDao().getActiveSemester()
                    val classes = if (activeSemester != null) {
                        db.classSessionDao().getClassesBySemester(activeSemester.id)
                    } else {
                        emptyList()
                    }
                    val allAttendances = db.attendanceDao().getAllAttendance()
                    val holidays = db.holidayDao().getAllHolidays()
                    val now = LocalDateTime.now()
                    val dndBufferMins = prefs.getInt("dnd_buffer_minutes", 5)

                    val notificationManager = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
                    val hasDndPermission = notificationManager.isNotificationPolicyAccessGranted

                    if (hasDndPermission) {
                        val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                        when (studyModeAction) {
                            "mute" -> {
                                val (activeNow, _) = AlarmScheduler.computeStudyModeBlockTriggers(
                                    classes = classes,
                                    activeSemester = activeSemester,
                                    holidays = holidays,
                                    dndBufferMinutes = dndBufferMins,
                                    now = now,
                                    attendances = allAttendances
                                )
                                if (activeNow) {
                                    val targetMode = if (prefs.getString("study_mode_type", "vibrate") == "mute") {
                                        AudioManager.RINGER_MODE_SILENT
                                    } else {
                                        AudioManager.RINGER_MODE_VIBRATE
                                    }
                                    val current = audioManager.ringerMode
                                    if (prefs.getInt("saved_ringer_mode", -1) == -1) {
                                        prefs.edit { putInt("saved_ringer_mode", current) }
                                    }
                                    if (current != targetMode) {
                                        audioManager.setRingerMode(targetMode)
                                    }
                                }
                            }
                            "unmute" -> {
                                AlarmScheduler.restoreSavedRingerIfNeeded(appContext, prefs)
                            }
                        }
                    }

                    AlarmScheduler.scheduleStudyModeAlarms(
                        context = appContext,
                        classes = classes,
                        enabled = true,
                        activeSemester = activeSemester,
                        holidays = holidays,
                        attendances = allAttendances
                    )
                } catch (e: Exception) {
                    Log.e("StudyMode", "Error processing study mode broadcast", e)
                } finally {
                    pendingResult.finish()
                }
            }
            return
        }

        // ── 3. Class / Task / Exam Reminder ───────────────────────────────────
        val id = intent.getIntExtra("id", -1)
        val reminderType = intent.getStringExtra("reminder_type")
        if (id <= 0 || reminderType !in ALLOWED_REMINDER_TYPES) {
            Log.w(TAG, "Ignored unknown/unidentified notification broadcast (id=$id, type=$reminderType)")
            return
        }
        val title = intent.getStringExtra("title") ?: "ClassFlow Reminder"
        val message = intent.getStringExtra("message") ?: "You have an upcoming event!"
        val courseId = intent.getStringExtra("courseId")
        val classId = intent.getStringExtra("classId")
        val isRecurring = intent.getBooleanExtra("is_recurring", false)
        val isShiftedOccurrence = intent.getBooleanExtra("is_shifted_occurrence", false)
        val scheduledStartTime = intent.getStringExtra("scheduled_start_time")

        val pendingResult = goAsync()
        receiverScope.launch {
            try {
                val prefs = appContext.getSharedPreferences("classflow_prefs", Context.MODE_PRIVATE)
                val db = TimetableDatabase.getInstance(appContext)
                val activeSemester = db.semesterDao().getActiveSemester()
                val today = LocalDate.now()
                val firedDate = AlarmScheduler.parseIsoDate(intent.getStringExtra("occurrence_date")) ?: today
                val firedDateStr = firedDate.toString()

                when (reminderType) {
                    "class" -> {
                        val notificationsEnabled = prefs.getBoolean("notifications_enabled", true)
                        if (!notificationsEnabled || classId.isNullOrBlank() || activeSemester == null) {
                            return@launch
                        }
                        if (!AlarmScheduler.isDateWithinSemester(firedDate, activeSemester)) {
                            Log.d(TAG, "Skipped class alarm outside semester bounds ($firedDateStr)")
                            return@launch
                        }

                        val session = db.classSessionDao().getClassById(classId)
                        if (session == null || (session.semesterId != null && session.semesterId != activeSemester.id)) {
                            return@launch
                        }

                        val isHoliday = db.holidayDao().getHolidaysByDate(firedDateStr).any { it.isAcademic }
                        if (isHoliday) {
                            Log.d(TAG, "Skipped class reminder on holiday ($firedDateStr)")
                        } else if (isShiftedOccurrence) {
                            val destAtts = db.attendanceDao().getAttendanceForDateOrShiftedTo(firedDateStr)
                            val activeShift = destAtts.any {
                                it.classId == classId &&
                                    AttendanceStatus.isShifted(it.status) &&
                                    it.shiftedToDate == firedDateStr
                            }
                            if (activeShift) {
                                AlarmScheduler.markClassOccurrenceFired(
                                    appContext, classId, firedDateStr, isShifted = true, scheduledStartTime = scheduledStartTime
                                )
                                NotificationHelper.showNotification(
                                    context = appContext,
                                    id = id,
                                    title = title,
                                    message = message,
                                    classId = classId,
                                    courseId = courseId,
                                    destination = "home",
                                    occurrenceDate = firedDateStr
                                )
                            }
                        } else {
                            val existingStatus = db.attendanceDao().getAttendanceForClassAndDate(classId, firedDateStr)?.status
                            val skipReminder = !session.isActiveOnDate(firedDate) ||
                                AttendanceStatus.isCancelled(existingStatus) ||
                                AttendanceStatus.isHoliday(existingStatus) ||
                                AttendanceStatus.isShifted(existingStatus)

                            if (!skipReminder) {
                                AlarmScheduler.markClassOccurrenceFired(
                                    appContext, classId, firedDateStr, isShifted = false,
                                    scheduledStartTime = scheduledStartTime ?: session.startTime
                                )
                                NotificationHelper.showNotification(
                                    context = appContext,
                                    id = id,
                                    title = title,
                                    message = message,
                                    classId = classId,
                                    courseId = courseId,
                                    destination = "home",
                                    occurrenceDate = firedDateStr
                                )
                            }
                        }

                        if (isRecurring) {
                            val buffer = prefs.getInt("class_reminder_buffer", 10)
                            val course = session.courseId.let { db.courseDao().getCourseById(it) }
                            val holidays = db.holidayDao().getAllHolidays()
                            val attendances = db.attendanceDao().getAllAttendance()
                            val nextPlan = AlarmScheduler.computeNextClassTrigger(
                                session = session,
                                course = course,
                                activeSemester = activeSemester,
                                attendances = attendances,
                                holidays = holidays,
                                bufferMinutes = buffer,
                                now = LocalDateTime.now(),
                                minOccurrenceDate = firedDate.plusDays(1)
                            )
                            if (nextPlan != null) {
                                val nextMs = nextPlan.fireDateTime.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                                AlarmScheduler.scheduleExactAlarm(
                                    context = appContext,
                                    id = nextPlan.alarmId,
                                    title = nextPlan.title,
                                    message = nextPlan.message,
                                    timeInMillis = nextMs,
                                    courseId = nextPlan.courseId,
                                    classId = nextPlan.sessionId,
                                    isRecurring = nextPlan.isRecurring,
                                    extraType = "class",
                                    occurrenceDate = nextPlan.occurrenceDate.toString(),
                                    scheduledStartTime = nextPlan.scheduledStartTime
                                )
                            }
                        }
                    }

                    "task" -> {
                        if (!prefs.getBoolean("task_reminder_enabled", true)) return@launch
                        val taskId = intent.getStringExtra("taskId")
                        if (!taskId.isNullOrBlank()) {
                            val task = db.taskDao().getTaskById(taskId) ?: return@launch
                            if (!task.status.equals("pending", ignoreCase = true)) return@launch
                            if (!task.courseId.isNullOrBlank()) {
                                if (activeSemester == null || AlarmScheduler.isSemesterEndedOn(today, activeSemester)) return@launch
                                val course = db.courseDao().getCourseById(task.courseId) ?: return@launch
                                if (course.semesterId != null && course.semesterId != activeSemester.id) return@launch
                            }
                        }
                        NotificationHelper.showNotification(
                            context = appContext,
                            id = id,
                            title = title,
                            message = message,
                            destination = "tasks"
                        )
                    }

                    "exam" -> {
                        if (!prefs.getBoolean("exam_reminder_enabled", true)) return@launch
                        if (activeSemester == null || AlarmScheduler.isSemesterEndedOn(today, activeSemester)) return@launch
                        val examId = intent.getLongExtra("examId", -1L)
                        if (examId > 0L) {
                            val exam = db.examDao().getExamById(examId) ?: return@launch
                            if (exam.isCompleted || exam.semesterId != activeSemester.id) return@launch
                        }
                        NotificationHelper.showNotification(
                            context = appContext,
                            id = id,
                            title = title,
                            message = message,
                            destination = "classes"
                        )
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed processing notification broadcast", e)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
