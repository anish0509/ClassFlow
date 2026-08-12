package com.anish18.classflow.core.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.util.Log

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

        // Show the notification immediately — all info is already in the Intent extras.
        // No database access needed at fire time.
        NotificationHelper.showNotification(context, id, title, message)
        Log.d("NotificationReceiver", "Notification shown: id=$id title='$title' isRecurring=$isRecurring")

        // Reschedule for next week ONLY if this alarm is explicitly marked as recurring (e.g. weekly classes)
        if (isRecurring && exactTimeMs > 0L) {
            AlarmScheduler.scheduleExactAlarm(
                context, id, title, message,
                exactTimeMs + WEEK_MS,
                courseId, classId,
                isRecurring = true
            )
        }
    }

    companion object {
        private const val WEEK_MS = 7L * 24 * 60 * 60 * 1000
    }
}
