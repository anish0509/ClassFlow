package com.anish18.classflow.core.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.anish18.classflow.core.data.repository.AppSettings
import com.anish18.classflow.core.data.repository.ExamRepository
import com.anish18.classflow.core.data.repository.TimetableRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject

@AndroidEntryPoint
class BootReceiver : BroadcastReceiver() {

    companion object {
        private const val TAG = "BootReceiver"
        private const val GO_ASYNC_TIMEOUT_MS = 8_500L
        private val receiverScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        private val HANDLED_ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED"
        )
    }

    @Inject
    lateinit var repository: TimetableRepository

    @Inject
    lateinit var examRepository: ExamRepository

    @Inject
    lateinit var appSettings: AppSettings

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action !in HANDLED_ACTIONS) return

        // Skip redundant immediate rescheduling when MainApplication just performed one.
        if (action == Intent.ACTION_BOOT_COMPLETED && !AlarmScheduler.tryClaimFullReschedule()) {
            Log.d(TAG, "Skipping duplicate boot reschedule; recent app startup already scheduled alarms")
            return
        }

        val appContext = context.applicationContext
        val pendingResult = goAsync()
        receiverScope.launch {
            try {
                withTimeoutOrNull(GO_ASYNC_TIMEOUT_MS) {
                    val activeSemester = repository.getActiveSemester()
                    val classes = repository.activeClassesFlow.first()
                    val courses = repository.activeCoursesFlow.first()
                    val holidays = repository.getAllHolidays()
                    val attendances = repository.getAllAttendance()

                    val classRemindersEnabled = appSettings.notificationsEnabled.first()
                    val classBuffer = appSettings.classReminderBuffer.first()
                    AlarmScheduler.rescheduleAllReminders(
                        context = appContext,
                        classes = classes,
                        courses = courses,
                        enabled = classRemindersEnabled,
                        bufferMinutes = classBuffer,
                        activeSemester = activeSemester,
                        attendances = attendances,
                        holidays = holidays
                    )

                    val tasks = repository.allTasksFlow.first()
                    val taskRemindersEnabled = appSettings.taskReminderEnabled.first()
                    val taskBuffer = appSettings.taskReminderBuffer.first()
                    AlarmScheduler.rescheduleAllTaskReminders(
                        context = appContext,
                        tasks = tasks,
                        courses = courses,
                        enabled = taskRemindersEnabled,
                        bufferMinutes = taskBuffer,
                        activeSemester = activeSemester
                    )

                    val exams = examRepository.getAllExamsFlow().first()
                    val examRemindersEnabled = appSettings.examReminderEnabled.first()
                    AlarmScheduler.rescheduleAllExamReminders(
                        context = appContext,
                        exams = exams,
                        courses = courses,
                        enabled = examRemindersEnabled,
                        activeSemester = activeSemester
                    )

                    val studyModeEnabled = appSettings.studyModeEnabled.first()
                    AlarmScheduler.scheduleStudyModeAlarms(
                        context = appContext,
                        classes = classes,
                        enabled = studyModeEnabled,
                        activeSemester = activeSemester,
                        holidays = holidays,
                        attendances = attendances
                    )

                    val dailyDigestEnabled = appSettings.dailyDigestEnabled.first()
                    val morningDigestTime = appSettings.morningDigestTime.first()
                    AlarmScheduler.scheduleDailyDigest(
                        context = appContext,
                        enabled = dailyDigestEnabled,
                        digestTime = morningDigestTime,
                        activeSemester = activeSemester
                    )

                    val liveClassEnabled = appSettings.liveClassNotificationEnabled.first()
                    AlarmScheduler.scheduleLiveClassTriggers(
                        context = appContext,
                        classes = classes,
                        enabled = liveClassEnabled,
                        activeSemester = activeSemester,
                        attendances = attendances,
                        holidays = holidays
                    )
                    AlarmScheduler.scheduleMidnightWidgetRefresh(appContext)
                    LiveClassNotificationUpdater.update(appContext)
                } ?: Log.w(TAG, "Timed out before completing all boot reschedule tasks for $action")
            } catch (e: Exception) {
                Log.w(TAG, "Failed boot reschedule for action=$action", e)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
