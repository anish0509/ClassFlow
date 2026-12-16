package com.anish18.classflow.core.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.util.Log
import androidx.core.app.NotificationManagerCompat
import androidx.glance.appwidget.updateAll
import com.anish18.classflow.core.data.database.TimetableDatabase
import com.anish18.classflow.core.data.model.Attendance
import com.anish18.classflow.core.data.model.AttendanceStatus
import com.anish18.classflow.core.widgets.ClassesWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.UUID

/**
 * Receives alarm broadcasts for class reminders, task reminders,
 * daily digest, and study-mode mute/unmute.
 *
 * Intentionally does NOT use @AndroidEntryPoint / Hilt injection.
 * Reason: Hilt component initialisation in a background alarm broadcast
 * is fragile (process may be freshly spawned, component graph timing
 * issues in release / R8-optimised builds).  Instead, everything this
 * receiver needs is already packed into the Intent extras at scheduling
 * time, or is readable via raw SharedPreferences.
 */
class NotificationReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {

        // ── 0A. One-Tap Notification Attendance Action ────────────────────────
        if (intent.action == NotificationHelper.ACTION_MARK_ATTENDANCE) {
            val notificationId = intent.getIntExtra(NotificationHelper.EXTRA_NOTIFICATION_ID, 0)
            val classId = intent.getStringExtra(NotificationHelper.EXTRA_CLASS_ID)
            val courseId = intent.getStringExtra(NotificationHelper.EXTRA_COURSE_ID)
            val status = intent.getStringExtra(NotificationHelper.EXTRA_STATUS)
            if (classId.isNullOrBlank() || status.isNullOrBlank()) return

            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO + SupervisorJob()).launch {
                try {
                    val db = TimetableDatabase.getInstance(context)
                    val resolvedCourseId = courseId?.takeIf { it.isNotBlank() }
                        ?: db.classSessionDao().getClassById(classId)?.courseId
                    if (resolvedCourseId != null) {
                        val todayStr = LocalDate.now().toString()
                        val existing = db.attendanceDao().getAttendanceForClassAndDate(classId, todayStr)
                        val nowStr = System.currentTimeMillis().toString()
                        val record = existing?.copy(
                            status = status,
                            markedAt = nowStr
                        ) ?: Attendance(
                            id = UUID.randomUUID().toString(),
                            classId = classId,
                            courseId = resolvedCourseId,
                            date = todayStr,
                            status = status,
                            markedAt = nowStr
                        )
                        db.attendanceDao().upsertAttendance(record)

                        if (notificationId != 0 && notificationId != NotificationHelper.LIVE_CLASS_NOTIFICATION_ID) {
                            NotificationManagerCompat.from(context).cancel(notificationId)
                        }
                        LiveClassNotificationUpdater.update(context)
                        ClassesWidget().updateAll(context)
                    }
                } catch (e: Exception) {
                    Log.e("NotificationReceiver", "Failed one-tap attendance action", e)
                } finally {
                    pendingResult.finish()
                }
            }
            return
        }

        // ── 0B. Live Ongoing Class Boundary Refresh ─────────────────────────
        if (intent.action == NotificationHelper.ACTION_UPDATE_LIVE_CLASS) {
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO + SupervisorJob()).launch {
                try {
                    LiveClassNotificationUpdater.update(context)
                    val prefs = context.getSharedPreferences("classflow_prefs", Context.MODE_PRIVATE)
                    val liveEnabled = prefs.getBoolean("live_class_notification_enabled", true)
                    val db = TimetableDatabase.getInstance(context)
                    val activeSemester = db.semesterDao().getActiveSemester()
                    val classes = if (activeSemester != null) {
                        db.classSessionDao().getClassesBySemester(activeSemester.id)
                    } else {
                        emptyList()
                    }
                    AlarmScheduler.scheduleLiveClassTriggers(context, classes, liveEnabled)
                } catch (e: Exception) {
                    Log.e("NotificationReceiver", "Failed refreshing live class notification", e)
                } finally {
                    pendingResult.finish()
                }
            }
            return
        }

        // ── 1. Daily Digest ───────────────────────────────────────────────────
        if (intent.getBooleanExtra("daily_digest", false)) {
            val prefs = context.getSharedPreferences("classflow_prefs", Context.MODE_PRIVATE)
            if (prefs.getBoolean("daily_digest_enabled", true)) {
                NotificationHelper.showNotification(
                    context, 999_001,
                    "Good morning! ☀️",
                    "Open ClassFlow to review your schedule and tasks."
                )
            }
            // Reschedule for tomorrow at the user's preferred morning digest time
            val digestTime = prefs.getString("morning_digest_time", "07:30") ?: "07:30"
            AlarmScheduler.scheduleDailyDigest(
                context,
                prefs.getBoolean("daily_digest_enabled", true),
                digestTime
            )
            return
        }

        // ── 2. Study-Mode mute / unmute ───────────────────────────────────────
        val studyModeAction = intent.getStringExtra("study_mode_action")
        if (studyModeAction != null) {
            val prefs = context.getSharedPreferences("classflow_prefs", Context.MODE_PRIVATE)
            val isStudyModeEnabled = prefs.getBoolean("study_mode_enabled", false)

            if (isStudyModeEnabled) {
                try {
                    val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
                    val hasDndPermission = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
                        notificationManager.isNotificationPolicyAccessGranted
                    } else {
                        true
                    }

                    if (hasDndPermission) {
                        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                        when (studyModeAction) {
                            "mute" -> {
                                val targetMode = if (prefs.getString("study_mode_type", "vibrate") == "mute") {
                                    AudioManager.RINGER_MODE_SILENT
                                } else {
                                    AudioManager.RINGER_MODE_VIBRATE
                                }

                                val current = audioManager.ringerMode
                                val saved = prefs.getInt("saved_ringer_mode", -1)
                                if (saved == -1) {
                                    prefs.edit().putInt("saved_ringer_mode", current).apply()
                                }

                                if (current != targetMode) {
                                    audioManager.setRingerMode(targetMode)
                                    Log.d("StudyMode", "Muted with target mode $targetMode. Saved mode: ${prefs.getInt("saved_ringer_mode", -1)}")
                                }
                            }
                            "unmute" -> {
                                val saved = prefs.getInt("saved_ringer_mode", -1)
                                if (saved != -1) {
                                    audioManager.setRingerMode(saved)
                                    prefs.edit().putInt("saved_ringer_mode", -1).apply()
                                    Log.d("StudyMode", "Restored ringer mode: $saved")
                                }
                            }
                        }
                    } else {
                        Log.w("StudyMode", "DND access policy not granted; skipping automatic ringer mode change")
                    }
                } catch (e: Exception) {
                    Log.e("StudyMode", "Error toggling ringer mode", e)
                }

                // Reschedule for next week (guaranteed future timestamp)
                val exactTimeMs = intent.getLongExtra("exact_time_ms", 0L)
                if (exactTimeMs > 0L) {
                    val id = intent.getIntExtra("id", 0)
                    var nextWeekMs = exactTimeMs + WEEK_MS
                    val nowMs = System.currentTimeMillis()
                    while (nextWeekMs <= nowMs) {
                        nextWeekMs += WEEK_MS
                    }
                    AlarmScheduler.scheduleStudyModeActionAlarm(
                        context, id, studyModeAction,
                        nextWeekMs
                    )
                }
            } else {
                Log.d("StudyMode", "Study Mode is disabled; skipping action and not rescheduling.")
            }
            return
        }

        // ── 3. Class / Task / Exam Reminder ───────────────────────────────────
        val id          = intent.getIntExtra("id", 0)
        val title       = intent.getStringExtra("title")    ?: "ClassFlow Reminder"
        val message     = intent.getStringExtra("message")  ?: "You have an upcoming event!"
        val exactTimeMs = intent.getLongExtra("exact_time_ms", 0L)
        val courseId    = intent.getStringExtra("courseId")
        val classId     = intent.getStringExtra("classId")
        val isRecurring = intent.getBooleanExtra("is_recurring", false)

        if (!classId.isNullOrBlank()) {
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO + SupervisorJob()).launch {
                try {
                    val todayStr = LocalDate.now().toString()
                    val db = TimetableDatabase.getInstance(context)
                    val isHoliday = db.holidayDao().getHolidaysByDate(todayStr).any { it.isAcademic }
                    val existingStatus = db.attendanceDao().getAttendanceForClassAndDate(classId, todayStr)?.status
                    val skipReminder = isHoliday ||
                        AttendanceStatus.isCancelled(existingStatus) ||
                        AttendanceStatus.isHoliday(existingStatus) ||
                        AttendanceStatus.isShifted(existingStatus)

                    if (!skipReminder) {
                        NotificationHelper.showNotification(
                            context = context,
                            id = id,
                            title = title,
                            message = message,
                            classId = classId,
                            courseId = courseId
                        )
                        Log.d("NotificationReceiver", "Class notification shown: id=$id classId=$classId")
                    } else {
                        Log.d("NotificationReceiver", "Skipped class reminder for holiday/cancelled classId=$classId")
                    }
                } catch (e: Exception) {
                    NotificationHelper.showNotification(
                        context = context,
                        id = id,
                        title = title,
                        message = message,
                        classId = classId,
                        courseId = courseId
                    )
                } finally {
                    rescheduleIfRecurring(context, id, title, message, exactTimeMs, courseId, classId, isRecurring)
                    pendingResult.finish()
                }
            }
            return
        }

        // Non-class notification (task / exam) — show immediately with no DB access needed.
        NotificationHelper.showNotification(context, id, title, message)
        Log.d("NotificationReceiver", "Notification shown: id=$id title='$title' isRecurring=$isRecurring")
        rescheduleIfRecurring(context, id, title, message, exactTimeMs, courseId, classId, isRecurring)
    }

    private fun rescheduleIfRecurring(
        context: Context,
        id: Int,
        title: String,
        message: String,
        exactTimeMs: Long,
        courseId: String?,
        classId: String?,
        isRecurring: Boolean
    ) {
        if (isRecurring && exactTimeMs > 0L) {
            var nextTimeMs = exactTimeMs + WEEK_MS
            val nowMs = System.currentTimeMillis()
            while (nextTimeMs <= nowMs) {
                nextTimeMs += WEEK_MS
            }
            AlarmScheduler.scheduleExactAlarm(
                context, id, title, message,
                nextTimeMs,
                courseId, classId,
                isRecurring = true
            )
        }
    }

    companion object {
        private const val WEEK_MS = 7L * 24 * 60 * 60 * 1000
    }
}
