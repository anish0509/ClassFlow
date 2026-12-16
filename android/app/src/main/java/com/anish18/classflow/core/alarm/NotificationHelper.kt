package com.anish18.classflow.core.alarm

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.anish18.classflow.MainActivity
import com.anish18.classflow.R

object NotificationHelper {
    const val CHANNEL_ID = "classflow_reminders"
    const val LIVE_CHANNEL_ID = "classflow_live_class"
    const val LIVE_CLASS_NOTIFICATION_ID = 998_001

    const val ACTION_MARK_ATTENDANCE = "com.anish18.classflow.ACTION_MARK_ATTENDANCE"
    const val ACTION_UPDATE_LIVE_CLASS = "com.anish18.classflow.ACTION_UPDATE_LIVE_CLASS"

    const val EXTRA_NOTIFICATION_ID = "notification_id"
    const val EXTRA_CLASS_ID = "class_id"
    const val EXTRA_COURSE_ID = "course_id"
    const val EXTRA_STATUS = "status"

    private val ATTENDANCE_ACTIONS = listOf(
        "present" to "Present",
        "absent" to "Absent",
        "cancelled" to "Cancelled"
    )

    fun createNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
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

    private fun createLaunchPendingIntent(context: Context, requestCode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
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
        courseId: String?
    ) {
        if (classId.isNullOrBlank()) return
        val baseCode = (notificationId and 0x0FFFFFFF) * 4
        ATTENDANCE_ACTIONS.forEachIndexed { index, (status, label) ->
            val actionIntent = Intent(context, NotificationReceiver::class.java).apply {
                action = ACTION_MARK_ATTENDANCE
                putExtra(EXTRA_NOTIFICATION_ID, notificationId)
                putExtra(EXTRA_CLASS_ID, classId)
                if (!courseId.isNullOrBlank()) {
                    putExtra(EXTRA_COURSE_ID, courseId)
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
        courseId: String? = null
    ) {
        if (!canPostNotifications(context)) return
        createNotificationChannel(context)

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(message)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(createLaunchPendingIntent(context, id))
            .setAutoCancel(true)

        appendAttendanceActions(builder, context, id, classId, courseId)

        try {
            NotificationManagerCompat.from(context).notify(id, builder.build())
        } catch (e: SecurityException) {
            e.printStackTrace()
        }
    }

    fun showLiveOngoingClassNotification(
        context: Context,
        classId: String,
        courseId: String,
        title: String,
        subtitle: String,
        endTimeMillis: Long,
        durationMillis: Long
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

        appendAttendanceActions(builder, context, LIVE_CLASS_NOTIFICATION_ID, classId, courseId)

        try {
            NotificationManagerCompat.from(context).notify(LIVE_CLASS_NOTIFICATION_ID, builder.build())
        } catch (e: SecurityException) {
            e.printStackTrace()
        }
    }

    fun dismissLiveOngoingClassNotification(context: Context) {
        try {
            NotificationManagerCompat.from(context).cancel(LIVE_CLASS_NOTIFICATION_ID)
        } catch (_: Exception) {
        }
    }
}
