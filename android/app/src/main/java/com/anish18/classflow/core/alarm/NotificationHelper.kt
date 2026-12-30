package com.anish18.classflow.core.alarm

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import com.anish18.classflow.MainActivity
import com.anish18.classflow.R
import java.time.LocalDate

object NotificationHelper {
    private const val TAG = "NotificationHelper"
    const val CHANNEL_ID = "classflow_reminders"
    const val LIVE_CHANNEL_ID = "classflow_live_class"
    const val LIVE_CLASS_NOTIFICATION_ID = 18_000_002

    const val ACTION_MARK_ATTENDANCE = "com.anish18.classflow.ACTION_MARK_ATTENDANCE"
    const val ACTION_UPDATE_LIVE_CLASS = "com.anish18.classflow.ACTION_UPDATE_LIVE_CLASS"
    const val ACTION_MIDNIGHT_WIDGET_REFRESH = "com.anish18.classflow.ACTION_MIDNIGHT_WIDGET_REFRESH"

    const val EXTRA_NOTIFICATION_ID = "notification_id"
    const val EXTRA_CLASS_ID = "class_id"
    const val EXTRA_COURSE_ID = "course_id"
    const val EXTRA_STATUS = "status"
    const val EXTRA_OCCURRENCE_DATE = "occurrence_date"

    private const val PI_PREFS_NAME = "classflow_notif_pi_map"
    private const val KEY_NEXT_SLOT = "next_slot"
    private const val LIVE_ACTION_BASE_CODE = 20_000_000
    private const val DYNAMIC_ACTION_BASE_CODE = 20_000_016
    private const val MAX_DYNAMIC_SLOTS = 100_000_000
    private const val MAX_STORED_MAPPINGS = 300
    private val slotLock = Any()

    private val ATTENDANCE_ACTIONS = listOf(
        "present" to "Present",
        "absent" to "Absent",
        "cancelled" to "Cancelled"
    )

    /** Pure collision-free request-code allocator (tested on JVM). */
    internal fun computeBaseRequestCode(
        notificationId: Int,
        classId: String,
        lookupSlot: (key: String) -> Int
    ): Int {
        if (notificationId == LIVE_CLASS_NOTIFICATION_ID) {
            return LIVE_ACTION_BASE_CODE
        }
        val namespace = when {
            notificationId in 0 until 2_000_000 -> "class"
            notificationId in 2_000_000 until 3_000_000 -> "shifted"
            else -> "other"
        }
        val slot = lookupSlot("$namespace:$notificationId:$classId")
            .coerceIn(1, MAX_DYNAMIC_SLOTS)
        return DYNAMIC_ACTION_BASE_CODE + (slot * 4)
    }

    private fun allocateBaseRequestCode(
        context: Context,
        notificationId: Int,
        classId: String
    ): Int = computeBaseRequestCode(notificationId, classId) { key ->
        synchronized(slotLock) {
            val prefs = context.getSharedPreferences(PI_PREFS_NAME, Context.MODE_PRIVATE)
            val mapKey = "slot_$key"
            val existing = prefs.getInt(mapKey, 0)
            if (existing > 0) return@computeBaseRequestCode existing

            val nextRaw = prefs.getInt(KEY_NEXT_SLOT, 1)
            val allocated = if (nextRaw in 1..MAX_DYNAMIC_SLOTS) nextRaw else 1
            val nextToSave = if (allocated >= MAX_DYNAMIC_SLOTS) 1 else allocated + 1
            val allEntries = prefs.all
            prefs.edit {
                if (allEntries.size > MAX_STORED_MAPPINGS) {
                    allEntries.keys
                        .filter { it.startsWith("slot_") }
                        .take(allEntries.size - MAX_STORED_MAPPINGS + 50)
                        .forEach { remove(it) }
                }
                putInt(mapKey, allocated)
                putInt(KEY_NEXT_SLOT, nextToSave)
            }
            allocated
        }
    }

    fun createNotificationChannel(context: Context) {
        val notificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val reminderChannel = NotificationChannel(
            CHANNEL_ID,
            "Reminders",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Notifications for class schedules, tasks, and exams"
        }

        val liveChannel = NotificationChannel(
            LIVE_CHANNEL_ID,
            "Live Class Countdown",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Silent ongoing countdown for your current lecture and next class"
            setShowBadge(false)
        }

        notificationManager.createNotificationChannel(reminderChannel)
        notificationManager.createNotificationChannel(liveChannel)
    }

    fun canPostNotifications(context: Context): Boolean {
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    private fun createLaunchPendingIntent(
        context: Context,
        requestCode: Int,
        destination: String = "home"
    ): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("destination", destination)
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun appendAttendanceActions(
        builder: NotificationCompat.Builder,
        context: Context,
        notificationId: Int,
        classId: String?,
        courseId: String?,
        occurrenceDate: String?
    ) {
        if (classId.isNullOrBlank()) return
        val baseCode = allocateBaseRequestCode(context, notificationId, classId)
        ATTENDANCE_ACTIONS.forEachIndexed { index, (status, label) ->
            val actionIntent = Intent(context, NotificationReceiver::class.java).apply {
                action = ACTION_MARK_ATTENDANCE
                putExtra(EXTRA_NOTIFICATION_ID, notificationId)
                putExtra(EXTRA_CLASS_ID, classId)
                if (!courseId.isNullOrBlank()) {
                    putExtra(EXTRA_COURSE_ID, courseId)
                }
                if (!occurrenceDate.isNullOrBlank()) {
                    putExtra(EXTRA_OCCURRENCE_DATE, occurrenceDate)
                }
                putExtra(EXTRA_STATUS, status)
            }
            val actionPendingIntent = PendingIntent.getBroadcast(
                context,
                baseCode + index + 1,
                actionIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(0, label, actionPendingIntent)
        }
    }

    fun showNotification(
        context: Context,
        id: Int,
        title: String,
        message: String,
        classId: String? = null,
        courseId: String? = null,
        destination: String = "home",
        occurrenceDate: String? = null
    ) {
        if (!canPostNotifications(context)) return
        createNotificationChannel(context)

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(createLaunchPendingIntent(context, id, destination))
            .setAutoCancel(true)

        appendAttendanceActions(builder, context, id, classId, courseId, occurrenceDate)

        try {
            NotificationManagerCompat.from(context).notify(id, builder.build())
        } catch (e: SecurityException) {
            Log.w(TAG, "Missing notification permission when posting id=$id", e)
        }
    }

    fun showLiveOngoingClassNotification(
        context: Context,
        classId: String,
        courseId: String,
        title: String,
        subtitle: String,
        endTimeMillis: Long,
        durationMillis: Long,
        occurrenceDate: String = LocalDate.now().toString()
    ) {
        if (!canPostNotifications(context)) return
        createNotificationChannel(context)

        val builder = NotificationCompat.Builder(context, LIVE_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(subtitle)
            .setStyle(NotificationCompat.BigTextStyle().bigText(subtitle))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setWhen(endTimeMillis)
            .setShowWhen(true)
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .setTimeoutAfter(durationMillis.coerceAtLeast(1_000L))
            .setContentIntent(createLaunchPendingIntent(context, LIVE_CLASS_NOTIFICATION_ID))

        appendAttendanceActions(
            builder,
            context,
            LIVE_CLASS_NOTIFICATION_ID,
            classId,
            courseId,
            occurrenceDate
        )

        try {
            NotificationManagerCompat.from(context).notify(LIVE_CLASS_NOTIFICATION_ID, builder.build())
        } catch (e: SecurityException) {
            Log.w(TAG, "Missing notification permission for live class notification", e)
        }
    }

    fun dismissLiveOngoingClassNotification(context: Context) {
        try {
            NotificationManagerCompat.from(context).cancel(LIVE_CLASS_NOTIFICATION_ID)
        } catch (e: Exception) {
            Log.w(TAG, "Failed to dismiss live class notification", e)
        }
    }
}
