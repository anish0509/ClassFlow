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
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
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

        // Start background flows to reschedule alarms on data / setting / semester changes
        observeAndRescheduleAlarms()
    }

    private fun observeAndRescheduleAlarms() {
        applicationScope.launch {
            combine(
                combine(
                    repository.activeSemesterFlow,
                    repository.activeClassesFlow,
                    repository.activeCoursesFlow
                ) { semester, classes, courses -> Triple(semester, classes, courses) },
                combine(
                    repository.allAttendanceFlow,
                    repository.allHolidaysFlow,
                    appSettings.notificationsEnabled,
                    appSettings.classReminderBuffer
                ) { attendances, holidays, enabled, buffer ->
                    listOf(attendances, holidays, enabled, buffer)
                }
            ) { (semester, classes, courses), extras ->
                @Suppress("UNCHECKED_CAST")
                val attendances = extras[0] as List<com.anish18.classflow.core.data.model.Attendance>
                @Suppress("UNCHECKED_CAST")
                val holidays = extras[1] as List<com.anish18.classflow.core.data.model.Holiday>
                val enabled = extras[2] as Boolean
                val buffer = extras[3] as Int
                try {
                    AlarmScheduler.rescheduleAllReminders(
                        context = this@MainApplication,
                        classes = classes,
                        courses = courses,
                        enabled = enabled,
                        bufferMinutes = buffer,
                        activeSemester = semester,
                        attendances = attendances,
                        holidays = holidays
                    )
                } catch (e: Exception) {
                    android.util.Log.e("MainApplication", "Error rescheduling class reminders", e)
                }
            }.collect { }
        }

        applicationScope.launch {
            combine(
                repository.activeSemesterFlow,
                repository.allTasksFlow,
                repository.activeCoursesFlow,
                appSettings.taskReminderEnabled,
                appSettings.taskReminderBuffer
            ) { semester, tasks, courses, enabled, buffer ->
                try {
                    AlarmScheduler.rescheduleAllTaskReminders(
                        context = this@MainApplication,
                        tasks = tasks,
                        courses = courses,
                        enabled = enabled,
                        bufferMinutes = buffer,
                        activeSemester = semester
                    )
                } catch (e: Exception) {
                    android.util.Log.e("MainApplication", "Error rescheduling task reminders", e)
                }
            }.collect { }
        }

        applicationScope.launch {
            combine(
                repository.activeSemesterFlow,
                examRepository.getAllExamsFlow(),
                repository.activeCoursesFlow,
                appSettings.examReminderEnabled
            ) { semester, exams, courses, enabled ->
                try {
                    AlarmScheduler.rescheduleAllExamReminders(
                        context = this@MainApplication,
                        exams = exams,
                        courses = courses,
                        enabled = enabled,
                        activeSemester = semester
                    )
                } catch (e: Exception) {
                    android.util.Log.e("MainApplication", "Error rescheduling exam reminders", e)
                }
            }.collect { }
        }

        applicationScope.launch {
            combine(
                combine(
                    repository.activeSemesterFlow,
                    repository.activeClassesFlow,
                    repository.allHolidaysFlow,
                    repository.allAttendanceFlow
                ) { semester, classes, holidays, attendances -> listOf(semester, classes, holidays, attendances) },
                combine(
                    appSettings.studyModeEnabled,
                    appSettings.studyModeType,
                    appSettings.dndBufferMinutes
                ) { enabled, _, _ -> enabled }
            ) { domainList, enabled ->
                val semester = domainList[0] as? com.anish18.classflow.core.data.model.Semester
                @Suppress("UNCHECKED_CAST")
                val classes = domainList[1] as List<com.anish18.classflow.core.data.model.ClassSession>
                @Suppress("UNCHECKED_CAST")
                val holidays = domainList[2] as List<com.anish18.classflow.core.data.model.Holiday>
                @Suppress("UNCHECKED_CAST")
                val attendances = domainList[3] as List<com.anish18.classflow.core.data.model.Attendance>
                try {
                    AlarmScheduler.scheduleStudyModeAlarms(
                        context = this@MainApplication,
                        classes = classes,
                        enabled = enabled,
                        activeSemester = semester,
                        holidays = holidays,
                        attendances = attendances
                    )
                } catch (e: Exception) {
                    android.util.Log.e("MainApplication", "Error scheduling study mode alarms", e)
                }
            }.collect { }
        }

        applicationScope.launch {
            combine(
                repository.activeSemesterFlow,
                appSettings.dailyDigestEnabled,
                appSettings.morningDigestTime
            ) { semester, enabled, time ->
                try {
                    AlarmScheduler.scheduleDailyDigest(
                        context = this@MainApplication,
                        enabled = enabled,
                        digestTime = time,
                        activeSemester = semester
                    )
                } catch (e: Exception) {
                    android.util.Log.e("MainApplication", "Error scheduling daily digest alarm", e)
                }
            }.collect { }
        }

        applicationScope.launch {
            combine(
                combine(
                    repository.activeSemesterFlow,
                    repository.activeClassesFlow,
                    repository.allAttendanceFlow
                ) { semester, classes, attendances -> Triple(semester, classes, attendances) },
                combine(
                    repository.allHolidaysFlow,
                    appSettings.liveClassNotificationEnabled
                ) { holidays, enabled -> Pair(holidays, enabled) }
            ) { (semester, classes, attendances), (holidays, enabled) ->
                try {
                    AlarmScheduler.scheduleLiveClassTriggers(
                        context = this@MainApplication,
                        classes = classes,
                        enabled = enabled,
                        activeSemester = semester,
                        attendances = attendances,
                        holidays = holidays
                    )
                    LiveClassNotificationUpdater.update(this@MainApplication)
                } catch (e: Exception) {
                    android.util.Log.e("MainApplication", "Error updating live class countdown", e)
                }
            }.collect { }
        }

        // Debounced/throttled automatic rolling .cf1 backup covering all domain tables
        applicationScope.launch {
            @OptIn(FlowPreview::class)
            combine(
                combine(
                    repository.allSemestersFlow,
                    repository.allCoursesFlow,
                    repository.allClassesFlow,
                    repository.allAttendanceFlow
                ) { sems, courses, classes, att -> sems.isNotEmpty() || courses.isNotEmpty() || classes.isNotEmpty() || att.isNotEmpty() },
                combine(
                    repository.allTasksFlow,
                    repository.allHolidaysFlow,
                    examRepository.getAllExamsFlow(),
                    repository.allSyllabusTopicsFlow
                ) { tasks, hols, exams, syl -> tasks.size + hols.size + exams.size + syl.size },
                appSettings.autoBackupEnabled,
                appSettings.autoBackupFolderUri
            ) { hasAcademicData, secondaryCount, enabled, _ ->
                enabled && (hasAcademicData || secondaryCount > 0)
            }
                .debounce(2_500L)
                .collectLatest { shouldBackup ->
                    if (!shouldBackup) return@collectLatest
                    val nowMs = System.currentTimeMillis()
                    val lastMs = appSettings.lastAutoBackupAt.value
                    val remainingMs = (5 * 60_000L) - (nowMs - lastMs)
                    if (remainingMs > 0L) {
                        delay(remainingMs)
                    }
                    if (!appSettings.autoBackupEnabled.value) return@collectLatest
                    val snapshotTimeMs = System.currentTimeMillis()
                    try {
                        val cf1 = repository.runInTransaction {
                            com.anish18.classflow.core.sync.AutoBackupManager.exportCompressedCf1(
                                semesters = repository.allSemestersFlow.first(),
                                courses = repository.allCoursesFlow.first(),
                                classes = repository.allClassesFlow.first(),
                                attendance = repository.allAttendanceFlow.first(),
                                tasks = repository.allTasksFlow.first(),
                                holidays = repository.allHolidaysFlow.first(),
                                exams = examRepository.getAllExamsFlow().first(),
                                syllabusTopics = repository.getAllSyllabusTopics(),
                                exportedAtMs = snapshotTimeMs
                            )
                        }
                        val written = com.anish18.classflow.core.sync.AutoBackupManager.writeBackupSnapshot(
                            context = this@MainApplication,
                            compressedCf1Payload = cf1,
                            folderTreeUriStr = appSettings.autoBackupFolderUri.value
                        )
                        if (written != null) {
                            appSettings.setLastAutoBackupAt(snapshotTimeMs)
                        }
                    } catch (e: Exception) {
                        android.util.Log.e("MainApplication", "Auto-backup error", e)
                    }
                }
        }
    }
}
