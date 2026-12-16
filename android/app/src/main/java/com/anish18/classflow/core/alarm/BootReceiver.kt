package com.anish18.classflow.core.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.anish18.classflow.core.data.repository.AppSettings
import com.anish18.classflow.core.data.repository.TimetableRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class BootReceiver : BroadcastReceiver() {

    @Inject
    lateinit var repository: TimetableRepository

    @Inject
    lateinit var examRepository: com.anish18.classflow.core.data.repository.ExamRepository

    @Inject
    lateinit var appSettings: AppSettings

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO + kotlinx.coroutines.SupervisorJob()).launch {
                try {
                    val classes = repository.activeClassesFlow.first()
                    val courses = repository.activeCoursesFlow.first()
                    
                    // Class reminders
                    val classRemindersEnabled = appSettings.notificationsEnabled.first()
                    val classBuffer = appSettings.classReminderBuffer.first()
                    AlarmScheduler.rescheduleAllReminders(context, classes, courses, classRemindersEnabled, classBuffer)

                    // Task reminders
                    val tasks = repository.allTasksFlow.first()
                    val taskRemindersEnabled = appSettings.taskReminderEnabled.first()
                    val taskBuffer = appSettings.taskReminderBuffer.first()
                    AlarmScheduler.rescheduleAllTaskReminders(context, tasks, courses, taskRemindersEnabled, taskBuffer)

                    // Exam reminders
                    val exams = examRepository.getAllExamsFlow().first()
                    AlarmScheduler.rescheduleAllExamReminders(context, exams, courses, true)

                    // Study Mode alarms
                    val studyModeEnabled = appSettings.studyModeEnabled.first()
                    AlarmScheduler.scheduleStudyModeAlarms(context, classes, studyModeEnabled)

                    // Daily Morning Digest
                    val dailyDigestEnabled = appSettings.dailyDigestEnabled.first()
                    val morningDigestTime = appSettings.morningDigestTime.first()
                    AlarmScheduler.scheduleDailyDigest(context, dailyDigestEnabled, morningDigestTime)

                    // Live ongoing class notification & boundary triggers
                    val liveClassEnabled = appSettings.liveClassNotificationEnabled.first()
                    AlarmScheduler.scheduleLiveClassTriggers(context, classes, liveClassEnabled)
                    LiveClassNotificationUpdater.update(context)
                } catch (e: Exception) {
                    e.printStackTrace()
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }
}
