package com.anish18.classflow

import android.app.Application
import com.anish18.classflow.core.data.repository.AppSettings
import com.anish18.classflow.core.data.repository.TimetableRepository
import com.anish18.classflow.core.alarm.AlarmScheduler
import com.anish18.classflow.core.alarm.LiveClassNotificationUpdater
import com.anish18.classflow.core.alarm.NotificationHelper
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class MainApplication : Application() {

    @Inject
    lateinit var repository: TimetableRepository

    @Inject
    lateinit var examRepository: com.anish18.classflow.core.data.repository.ExamRepository

    @Inject
    lateinit var appSettings: AppSettings

    private val applicationScope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    override fun onCreate() {
        super.onCreate()
        if (com.anish18.classflow.core.designsystem.glass.agsl.isAGSLShaderSupported()) {
            com.anish18.classflow.core.designsystem.glass.agsl.internal.GlassAgslAssets.bind(assets)
        }
        NotificationHelper.createNotificationChannel(this)
        
        // Schedule daily digest with current user preferences
        AlarmScheduler.scheduleDailyDigest(
            this,
            appSettings.dailyDigestEnabled.value,
            appSettings.morningDigestTime.value
        )

        // Start background flows to reschedule alarms on data / setting changes
        observeAndRescheduleAlarms()
    }

    private fun observeAndRescheduleAlarms() {
        applicationScope.launch {
            combine(
                repository.activeClassesFlow,
                appSettings.notificationsEnabled,
                appSettings.classReminderBuffer
            ) { classes, enabled, buffer ->
                Triple(classes, enabled, buffer)
            }.collect { (classes, enabled, buffer) ->
                try {
                    val courses = repository.activeCoursesFlow.first()
                    AlarmScheduler.rescheduleAllReminders(this@MainApplication, classes, courses, enabled, buffer)
                } catch (e: Exception) {
                    android.util.Log.e("MainApplication", "Error rescheduling class reminders", e)
                }
            }
        }

        applicationScope.launch {
            combine(
                repository.allTasksFlow,
                appSettings.taskReminderEnabled,
                appSettings.taskReminderBuffer
            ) { tasks, enabled, buffer ->
                Triple(tasks, enabled, buffer)
            }.collect { (tasks, enabled, buffer) ->
                try {
                    val courses = repository.activeCoursesFlow.first()
                    AlarmScheduler.rescheduleAllTaskReminders(this@MainApplication, tasks, courses, enabled, buffer)
                } catch (e: Exception) {
                    android.util.Log.e("MainApplication", "Error rescheduling task reminders", e)
                }
            }
        }

        applicationScope.launch {
            combine(
                examRepository.getAllExamsFlow(),
                repository.activeCoursesFlow
            ) { exams, courses ->
                Pair(exams, courses)
            }.collect { (exams, courses) ->
                try {
                    AlarmScheduler.rescheduleAllExamReminders(this@MainApplication, exams, courses, true)
                } catch (e: Exception) {
                    android.util.Log.e("MainApplication", "Error rescheduling exam reminders", e)
                }
            }
        }

        applicationScope.launch {
            combine(
                repository.activeClassesFlow,
                appSettings.studyModeEnabled
            ) { classes, enabled ->
                Pair(classes, enabled)
            }.collect { (classes, enabled) ->
                try {
                    AlarmScheduler.scheduleStudyModeAlarms(this@MainApplication, classes, enabled)
                } catch (e: Exception) {
                    android.util.Log.e("MainApplication", "Error scheduling study mode alarms", e)
                }
            }
        }

        applicationScope.launch {
            combine(
                appSettings.dailyDigestEnabled,
                appSettings.morningDigestTime
            ) { enabled, time ->
                Pair(enabled, time)
            }.collect { (enabled, time) ->
                try {
                    AlarmScheduler.scheduleDailyDigest(this@MainApplication, enabled, time)
                } catch (e: Exception) {
                    android.util.Log.e("MainApplication", "Error scheduling daily digest alarm", e)
                }
            }
        }

        applicationScope.launch {
            combine(
                repository.activeClassesFlow,
                repository.activeCoursesFlow,
                repository.allAttendanceFlow,
                repository.allHolidaysFlow,
                appSettings.liveClassNotificationEnabled
            ) { classes, _, _, _, enabled ->
                Pair(classes, enabled)
            }.collect { (classes, enabled) ->
                try {
                    AlarmScheduler.scheduleLiveClassTriggers(this@MainApplication, classes, enabled)
                    LiveClassNotificationUpdater.update(this@MainApplication)
                } catch (e: Exception) {
                    android.util.Log.e("MainApplication", "Error updating live class countdown", e)
                }
            }
        }

        // Throttled automatic rolling .cf1 backup on domain changes
        applicationScope.launch {
            combine(
                repository.allSemestersFlow,
                repository.allCoursesFlow,
                repository.allClassesFlow,
                repository.allTasksFlow,
                appSettings.autoBackupEnabled
            ) { semesters, courses, classes, tasks, enabled ->
                Triple(enabled && (semesters.isNotEmpty() || courses.isNotEmpty()), classes.size + tasks.size, enabled)
            }.collect { (shouldBackup, _, _) ->
                if (!shouldBackup) return@collect
                val nowMs = System.currentTimeMillis()
                val lastMs = appSettings.lastAutoBackupAt.value
                if (nowMs - lastMs < 5 * 60_000L) return@collect
                try {
                    val cf1 = com.anish18.classflow.core.sync.AutoBackupManager.exportCompressedCf1(
                        semesters = repository.allSemestersFlow.first(),
                        courses = repository.allCoursesFlow.first(),
                        classes = repository.allClassesFlow.first(),
                        attendance = repository.allAttendanceFlow.first(),
                        tasks = repository.allTasksFlow.first(),
                        holidays = repository.allHolidaysFlow.first(),
                        exams = examRepository.getAllExamsFlow().first(),
                        syllabusTopics = repository.getAllSyllabusTopics(),
                        exportedAtMs = nowMs
                    )
                    val written = com.anish18.classflow.core.sync.AutoBackupManager.writeBackupSnapshot(
                        context = this@MainApplication,
                        compressedCf1Payload = cf1,
                        folderTreeUriStr = appSettings.autoBackupFolderUri.value
                    )
                    if (written != null) {
                        appSettings.setLastAutoBackupAt(nowMs)
                    }
                } catch (e: Exception) {
                    android.util.Log.e("MainApplication", "Auto-backup error", e)
                }
            }
        }
    }
}
