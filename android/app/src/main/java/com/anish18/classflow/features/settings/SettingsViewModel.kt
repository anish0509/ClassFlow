package com.anish18.classflow.features.settings

import android.content.Context
import android.media.AudioManager
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.anish18.classflow.core.data.model.*
import com.anish18.classflow.core.data.repository.AppSettings
import com.anish18.classflow.core.data.repository.TimetableRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.CoroutineDispatcher
import com.anish18.classflow.core.data.di.IoDispatcher
import com.anish18.classflow.core.data.di.DefaultDispatcher
import java.security.MessageDigest
import java.util.UUID
import javax.inject.Inject
import com.anish18.classflow.core.ai.GeminiAssistantClient
import com.anish18.classflow.core.data.repository.ExamRepository
import com.anish18.classflow.core.designsystem.components.GlobalUndoManager

data class BackupMetadata(
    val schemaVersion: String = "1.0",
    val appVersion: String = "1.0.0",
    val exportedAt: Long
)

data class MinifiedBackupData(
    val sem: List<Semester>,
    val crs: List<Course>,
    val cls: List<ClassSession>,
    val att: List<Attendance>,
    val tsk: List<Task>,
    val hol: List<Holiday>? = emptyList(),
    val exm: List<Exam>? = emptyList(),
    val syl: List<SyllabusTopic>? = emptyList()
)

data class LanSyncUiState(
    val isHosting: Boolean = false,
    val isReceiving: Boolean = false,
    val host: String = "",
    val port: Int = 0,
    val syncCode: String = "",
    val pairingUri: String = "",
    val statusMessage: String? = null,
    val errorMessage: String? = null,
    val pendingEnvelope: com.anish18.classflow.core.sync.LanSyncEnvelope? = null
)

data class UnifiedBackupPayload(
    val metadata: BackupMetadata,
    val checksum: String,
    val data: MinifiedBackupData
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val repository: TimetableRepository,
    private val examRepository: ExamRepository,
    private val geminiClient: GeminiAssistantClient,
    private val appSettings: AppSettings,
    private val undoManager: GlobalUndoManager,
    @dagger.hilt.android.qualifiers.ApplicationContext private val appContext: android.content.Context,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    @DefaultDispatcher private val defaultDispatcher: CoroutineDispatcher
) : ViewModel() {

    val semesters: StateFlow<List<Semester>> = repository.allSemestersFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeSemester: StateFlow<Semester?> = repository.activeSemesterFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val courses: StateFlow<List<Course>> = repository.activeCoursesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val classes: StateFlow<List<ClassSession>> = repository.activeClassesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val tasks: StateFlow<List<Task>> = repository.allTasksFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val exams: StateFlow<List<Exam>> = examRepository.getAllExamsFlow()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val backgroundStyle: StateFlow<String> = appSettings.backgroundStyle
    val wallpaperType: StateFlow<String> = appSettings.wallpaperType
    val wallpaperColorHex: StateFlow<String> = appSettings.wallpaperColorHex
    val wallpaperGradientId: StateFlow<String> = appSettings.wallpaperGradientId
    val wallpaperImageUri: StateFlow<String?> = appSettings.wallpaperImageUri
    val wallpaperDimLevel: StateFlow<Float> = appSettings.wallpaperDimLevel
    val showTasksOnTimetable: StateFlow<Boolean> = appSettings.showTasksOnTimetable
    val notificationsEnabled: StateFlow<Boolean> = appSettings.notificationsEnabled
    val classReminderBuffer: StateFlow<Int> = appSettings.classReminderBuffer
    val taskReminderEnabled: StateFlow<Boolean> = appSettings.taskReminderEnabled
    val taskReminderBuffer: StateFlow<Int> = appSettings.taskReminderBuffer
    val examReminderEnabled: StateFlow<Boolean> = appSettings.examReminderEnabled
    val liveClassNotificationEnabled: StateFlow<Boolean> = appSettings.liveClassNotificationEnabled
    val autoBackupEnabled: StateFlow<Boolean> = appSettings.autoBackupEnabled
    val autoBackupFolderUri: StateFlow<String?> = appSettings.autoBackupFolderUri
    val lastAutoBackupAt: StateFlow<Long> = appSettings.lastAutoBackupAt

    private val _lanSyncState = kotlinx.coroutines.flow.MutableStateFlow(LanSyncUiState())
    val lanSyncState: StateFlow<LanSyncUiState> = _lanSyncState
    private var activeLanServer: com.anish18.classflow.core.sync.LanSyncServerSession? = null
    private var activeLanJob: kotlinx.coroutines.Job? = null

    val morningDigestEnabled: StateFlow<Boolean> = appSettings.morningDigestEnabled
    val morningDigestTime: StateFlow<String> = appSettings.morningDigestTime

    val geminiApiKey: StateFlow<String?> = appSettings.geminiApiKey
    val geminiModel: StateFlow<String> = appSettings.geminiModel

    fun setGeminiApiKey(key: String?) {
        appSettings.setGeminiApiKey(key)
    }

    fun setGeminiModel(model: String) {
        appSettings.setGeminiModel(model)
    }

    suspend fun testGeminiConnection(apiKey: String, model: String): Result<String> =
        geminiClient.testConnection(apiKey, model)

    fun setMorningDigestEnabled(enabled: Boolean) {
        appSettings.setMorningDigestEnabled(enabled)
        appSettings.setDailyDigestEnabled(enabled)
        com.anish18.classflow.core.alarm.AlarmScheduler.scheduleDailyDigest(
            appContext,
            enabled,
            appSettings.morningDigestTime.value
        )
    }

    fun setMorningDigestTime(time: String) {
        appSettings.setMorningDigestTime(time)
        com.anish18.classflow.core.alarm.AlarmScheduler.scheduleDailyDigest(
            appContext,
            appSettings.dailyDigestEnabled.value,
            time
        )
    }

    fun setWallpaperType(type: String) {
        appSettings.setWallpaperType(type)
    }

    fun setWallpaperColorHex(hex: String) {
        appSettings.setWallpaperColorHex(hex)
    }

    fun setWallpaperGradientId(id: String) {
        appSettings.setWallpaperGradientId(id)
    }

    fun setWallpaperImageUri(uriStr: String?) {
        appSettings.setWallpaperImageUri(uriStr)
    }

    fun setWallpaperDimLevel(level: Float) {
        appSettings.setWallpaperDimLevel(level)
    }

    val studyModeEnabled: StateFlow<Boolean> = appSettings.studyModeEnabled
    val studyModeType: StateFlow<String> = appSettings.studyModeType

    fun setStudyModeEnabled(enabled: Boolean) {
        appSettings.setStudyModeEnabled(enabled)
        viewModelScope.launch(ioDispatcher) {
            try {
                val classes = repository.activeClassesFlow.first()
                com.anish18.classflow.core.alarm.AlarmScheduler.scheduleStudyModeAlarms(
                    appContext, classes, enabled
                )
                if (!enabled) {
                    val notificationManager = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
                    val hasDndPermission = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
                        notificationManager.isNotificationPolicyAccessGranted
                    } else {
                        true
                    }
                    if (hasDndPermission) {
                        val prefs = appContext.getSharedPreferences("classflow_prefs", Context.MODE_PRIVATE)
                        val saved = prefs.getInt("saved_ringer_mode", -1)
                        if (saved != -1) {
                            val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                            audioManager.setRingerMode(saved)
                            prefs.edit().putInt("saved_ringer_mode", -1).apply()
                        }
                    }
                }
            } catch (e: Exception) {
                // ignore
            }
        }
    }

    fun setStudyModeType(type: String) {
        appSettings.setStudyModeType(type)
        viewModelScope.launch(ioDispatcher) {
            try {
                val classes = repository.activeClassesFlow.first()
                val enabled = appSettings.studyModeEnabled.value
                com.anish18.classflow.core.alarm.AlarmScheduler.scheduleStudyModeAlarms(
                    appContext, classes, enabled
                )
            } catch (e: Exception) {
                // ignore
            }
        }
    }

    val dndBufferMinutes: StateFlow<Int> = appSettings.dndBufferMinutes

    fun setDndBufferMinutes(minutes: Int) {
        appSettings.setDndBufferMinutes(minutes)
    }



    val dailyDigestEnabled: StateFlow<Boolean> = appSettings.dailyDigestEnabled

    fun setDailyDigestEnabled(enabled: Boolean) {
        appSettings.setDailyDigestEnabled(enabled)
        appSettings.setMorningDigestEnabled(enabled)
        com.anish18.classflow.core.alarm.AlarmScheduler.scheduleDailyDigest(
            appContext,
            enabled,
            appSettings.morningDigestTime.value
        )
    }



    /**
     * Force-reschedule all class and task alarms immediately.
     * Returns a summary string e.g. "Scheduled 8 class alarms, 3 task alarms."
     */
    fun forceRescheduleAlarms(onResult: (String) -> Unit) {
        viewModelScope.launch(ioDispatcher) {
            try {
                val classes = repository.activeClassesFlow.first()
                val courses = repository.activeCoursesFlow.first()
                val tasks = repository.allTasksFlow.first()
                val enabled = appSettings.notificationsEnabled.value
                val classBuffer = appSettings.classReminderBuffer.value
                val taskEnabled = appSettings.taskReminderEnabled.value
                val taskBuffer = appSettings.taskReminderBuffer.value
                val studyMode = appSettings.studyModeEnabled.value

                com.anish18.classflow.core.alarm.AlarmScheduler.rescheduleAllReminders(
                    appContext, classes, courses, enabled, classBuffer
                )
                com.anish18.classflow.core.alarm.AlarmScheduler.rescheduleAllTaskReminders(
                    appContext, tasks, courses, taskEnabled, taskBuffer
                )
                com.anish18.classflow.core.alarm.AlarmScheduler.scheduleStudyModeAlarms(
                    appContext, classes, studyMode
                )

                val classCount = if (enabled) classes.size else 0
                val taskCount = if (taskEnabled) tasks.count { it.status == "pending" && it.dueDate != null } else 0
                val msg = "✅ Rescheduled $classCount class alarm(s), $taskCount task alarm(s)."
                onResult(msg)
            } catch (e: Exception) {
                onResult("❌ Error: ${e.message}")
            }
        }
    }

    fun setBackgroundStyle(style: String) {
        appSettings.setBackgroundStyle(style)
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        appSettings.setNotificationsEnabled(enabled)
    }

    fun setClassReminderBuffer(buffer: Int) {
        appSettings.setClassReminderBuffer(buffer)
    }

    fun setTaskReminderEnabled(enabled: Boolean) {
        appSettings.setTaskReminderEnabled(enabled)
    }

    fun setTaskReminderBuffer(buffer: Int) {
        appSettings.setTaskReminderBuffer(buffer)
    }

    fun setExamReminderEnabled(enabled: Boolean) {
        appSettings.setExamReminderEnabled(enabled)
    }

    fun setLiveClassNotificationEnabled(enabled: Boolean) {
        appSettings.setLiveClassNotificationEnabled(enabled)
        viewModelScope.launch(ioDispatcher) {
            val classes = repository.activeClassesFlow.first()
            com.anish18.classflow.core.alarm.AlarmScheduler.scheduleLiveClassTriggers(
                appContext, classes, enabled
            )
            com.anish18.classflow.core.alarm.LiveClassNotificationUpdater.update(appContext)
        }
    }

    fun setShowTasksOnTimetable(show: Boolean) {
        appSettings.setShowTasksOnTimetable(show)
    }



    fun addSemester(name: String, startDate: String, endDate: String, setAsActive: Boolean = false) {
        viewModelScope.launch {
            val isFirst = semesters.value.isEmpty()
            val makeActive = isFirst || setAsActive
            val newId = UUID.randomUUID().toString()
            val newSemester = Semester(
                id = newId,
                name = name,
                startDate = startDate,
                endDate = endDate,
                isActive = makeActive
            )
            repository.insertSemester(newSemester)
            if (makeActive) {
                repository.setActiveSemester(newId)
            }
        }
    }

    fun updateSemester(semester: Semester) {
        viewModelScope.launch {
            repository.updateSemester(semester)
            if (semester.isActive) {
                repository.setActiveSemester(semester.id)
            }
        }
    }

    fun setActiveSemester(semesterId: String) {
        viewModelScope.launch {
            repository.setActiveSemester(semesterId)
        }
    }

    fun deleteSemester(semester: Semester) {
        viewModelScope.launch {
            repository.deleteSemester(semester)
            undoManager.triggerUndo("Semester deleted") {
                repository.insertSemester(semester)
            }
        }
    }

    fun seedDemoData() {
        viewModelScope.launch {
            repository.seedDemoData()
        }
    }

    fun clearAllData() {
        viewModelScope.launch {
            val prevSemesters = repository.allSemestersFlow.first()
            val prevCourses = repository.activeCoursesFlow.first()
            val prevClasses = repository.activeClassesFlow.first()
            val prevAttendance = repository.allAttendanceFlow.first()
            val prevTasks = repository.allTasksFlow.first()
            val prevHolidays = repository.allHolidaysFlow.first()
            // Snapshot exams so they are restored correctly on undo.
            val prevExams = examRepository.getAllExamsFlow().first()

            repository.clearAllData()

            undoManager.triggerUndo("All data cleared") {
                prevSemesters.forEach { repository.insertSemester(it) }
                prevCourses.forEach { repository.insertCourse(it) }
                prevClasses.forEach { repository.insertClass(it) }
                prevAttendance.forEach { repository.insertAttendance(it) }
                prevTasks.forEach { repository.insertTask(it) }
                prevHolidays.forEach { repository.addHoliday(it.date, it.reason) }
                prevExams.forEach { examRepository.addExam(it) }
            }
        }
    }

    val holidays: StateFlow<List<Holiday>> = repository.allHolidaysFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun addHoliday(date: String, reason: String, isAcademic: Boolean = true) {
        viewModelScope.launch {
            val holiday = repository.addHoliday(date, reason, isAcademic)
            undoManager.triggerUndo("Holiday added") {
                repository.removeHoliday(holiday)
            }
        }
    }

    fun removeHoliday(holiday: Holiday) {
        viewModelScope.launch {
            repository.removeHoliday(holiday)
            undoManager.triggerUndo("Holiday removed") {
                repository.insertHoliday(holiday)
            }
        }
    }

    fun importGoogleCalendarFestivals() {
        viewModelScope.launch {
            val festivals = listOf(
                // 2025
                "2025-01-01" to "New Year's Day",
                "2025-01-14" to "Makar Sankranti / Pongal",
                "2025-01-26" to "Republic Day",
                "2025-02-26" to "Maha Shivratri",
                "2025-03-13" to "Holika Dahan",
                "2025-03-14" to "Holi",
                "2025-03-31" to "Eid al-Fitr",
                "2025-04-11" to "Good Friday",
                "2025-04-14" to "Ambedkar Jayanti",
                "2025-06-07" to "Eid al-Adha",
                "2025-08-15" to "Independence Day",
                "2025-08-16" to "Krishna Janmashtami",
                "2025-08-27" to "Ganesh Chaturthi",
                "2025-10-02" to "Gandhi Jayanti",
                "2025-10-02" to "Dussehra",
                "2025-10-20" to "Diwali",
                "2025-12-25" to "Christmas Day",

                // 2026
                "2026-01-01" to "New Year's Day",
                "2026-01-14" to "Makar Sankranti / Pongal",
                "2026-01-26" to "Republic Day",
                "2026-02-15" to "Maha Shivratri",
                "2026-03-03" to "Holika Dahan",
                "2026-03-04" to "Holi",
                "2026-03-20" to "Eid al-Fitr",
                "2026-04-03" to "Good Friday",
                "2026-04-14" to "Ambedkar Jayanti",
                "2026-05-27" to "Eid al-Adha",
                "2026-08-15" to "Independence Day",
                "2026-09-04" to "Krishna Janmashtami",
                "2026-09-15" to "Ganesh Chaturthi",
                "2026-10-02" to "Gandhi Jayanti",
                "2026-10-20" to "Dussehra",
                "2026-11-08" to "Diwali",
                "2026-12-25" to "Christmas Day",

                // 2027
                "2027-01-01" to "New Year's Day",
                "2027-01-14" to "Makar Sankranti / Pongal",
                "2027-01-26" to "Republic Day",
                "2027-03-06" to "Maha Shivratri",
                "2027-03-22" to "Holika Dahan",
                "2027-03-23" to "Holi",
                "2027-03-10" to "Eid al-Fitr",
                "2027-03-26" to "Good Friday",
                "2027-04-14" to "Ambedkar Jayanti",
                "2027-05-16" to "Eid al-Adha",
                "2027-08-15" to "Independence Day",
                "2027-08-25" to "Krishna Janmashtami",
                "2027-09-04" to "Ganesh Chaturthi",
                "2027-10-02" to "Gandhi Jayanti",
                "2027-10-09" to "Dussehra",
                "2027-10-29" to "Diwali",
                "2027-12-25" to "Christmas Day"
            )

            val existingHolidays = repository.allHolidaysFlow.first()
            val newHolidays = festivals.mapNotNull { (dateStr, reason) ->
                val alreadyExists = existingHolidays.any { it.date == dateStr && it.reason.equals(reason, ignoreCase = true) }
                if (!alreadyExists) {
                    Holiday(id = UUID.randomUUID().toString(), date = dateStr, reason = reason)
                } else null
            }

            if (newHolidays.isNotEmpty()) {
                repository.addHolidays(newHolidays)
                undoManager.triggerUndo("Imported ${newHolidays.size} Google Calendar festivals") {
                    newHolidays.forEach { repository.removeHoliday(it) }
                }
            }
        }
    }

    private fun getNormalizedJsonString(element: com.google.gson.JsonElement): String =
        com.anish18.classflow.core.sync.AutoBackupManager.normalizedJsonString(element)

    private fun calculateSha256(content: String): String =
        com.anish18.classflow.core.sync.AutoBackupManager.sha256Hex(content)

    private suspend fun buildUnifiedBackupJson(): String = withContext(ioDispatcher) {
        com.anish18.classflow.core.sync.AutoBackupManager.buildUnifiedBackupJson(
            semesters = repository.allSemestersFlow.first(),
            courses = repository.allCoursesFlow.first(),
            classes = repository.allClassesFlow.first(),
            attendance = repository.allAttendanceFlow.first(),
            tasks = repository.allTasksFlow.first(),
            holidays = repository.allHolidaysFlow.first(),
            exams = examRepository.getAllExamsFlow().first(),
            syllabusTopics = repository.getAllSyllabusTopics()
        )
    }

    fun exportBackup(onExportReady: (String) -> Unit) {
        viewModelScope.launch {
            try {
                val finalJson = buildUnifiedBackupJson()
                onExportReady(finalJson)
            } catch (e: java.lang.Exception) {
                e.printStackTrace()
            }
        }
    }

    fun setAutoBackupEnabled(enabled: Boolean) {
        appSettings.setAutoBackupEnabled(enabled)
        if (enabled) runAutoBackupNow()
    }

    fun setAutoBackupFolderUri(uri: android.net.Uri?) {
        if (uri == null) {
            appSettings.setAutoBackupFolderUri(null)
            return
        }
        try {
            val flags = android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or
                android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            appContext.contentResolver.takePersistableUriPermission(uri, flags)
        } catch (_: Exception) {
        }
        appSettings.setAutoBackupFolderUri(uri.toString())
        runAutoBackupNow()
    }

    fun runAutoBackupNow(onComplete: ((Boolean) -> Unit)? = null) {
        viewModelScope.launch {
            val ok = withContext(ioDispatcher) {
                try {
                    val json = buildUnifiedBackupJson()
                    val compressed = compressQrPayload(json)
                    val file = com.anish18.classflow.core.sync.AutoBackupManager.writeBackupSnapshot(
                        context = appContext,
                        compressedCf1Payload = compressed,
                        folderTreeUriStr = appSettings.autoBackupFolderUri.value
                    )
                    if (file != null) {
                        appSettings.setLastAutoBackupAt(System.currentTimeMillis())
                        true
                    } else {
                        false
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                    false
                }
            }
            onComplete?.invoke(ok)
        }
    }

    fun startLanSendSession() {
        stopLanSendSession()
        viewModelScope.launch {
            val startResult = withContext(ioDispatcher) {
                com.anish18.classflow.core.sync.LanSyncManager.startServer()
            }
            startResult.onFailure { err ->
                _lanSyncState.value = LanSyncUiState(errorMessage = err.message ?: "Could not start LAN sync server")
                return@launch
            }
            val server = startResult.getOrThrow()
            activeLanServer = server
            _lanSyncState.value = LanSyncUiState(
                isHosting = true,
                host = server.host,
                port = server.port,
                syncCode = server.syncCode,
                pairingUri = server.pairingUri(),
                statusMessage = "Waiting on ${server.host}:${server.port} • Code ${server.syncCode}"
            )

            activeLanJob = launch(ioDispatcher) {
                val envelope = runCatching {
                    val semesters = repository.allSemestersFlow.first()
                    val courses = repository.allCoursesFlow.first()
                    val classes = repository.allClassesFlow.first()
                    val tasks = repository.allTasksFlow.first()
                    val exams = examRepository.getAllExamsFlow().first()
                    val topics = repository.getAllSyllabusTopics()
                    val payload = compressQrPayload(buildUnifiedBackupJson())
                    com.anish18.classflow.core.sync.LanSyncEnvelope(
                        senderDevice = com.anish18.classflow.core.sync.LanSyncManager.deviceDisplayName(),
                        semestersCount = semesters.size,
                        coursesCount = courses.size,
                        classesCount = classes.size,
                        tasksCount = tasks.size,
                        examsCount = exams.size,
                        topicsCount = topics.size,
                        backupPayload = payload
                    )
                }.onFailure { err ->
                    server.close()
                    activeLanServer = null
                    _lanSyncState.value = _lanSyncState.value.copy(
                        isHosting = false,
                        errorMessage = err.message ?: "Failed preparing encrypted backup"
                    )
                }.getOrNull()

                if (envelope != null) {
                    val transferResult = server.awaitSingleTransfer(envelope)
                    server.close()
                    activeLanServer = null
                    transferResult.onSuccess { msg ->
                        _lanSyncState.value = _lanSyncState.value.copy(
                            isHosting = false,
                            statusMessage = msg,
                            errorMessage = null
                        )
                    }.onFailure { err ->
                        if (_lanSyncState.value.isHosting) {
                            _lanSyncState.value = _lanSyncState.value.copy(
                                isHosting = false,
                                errorMessage = err.message ?: "Transfer timed out"
                            )
                        }
                    }
                }
            }
        }
    }

    fun stopLanSendSession() {
        activeLanJob?.cancel()
        activeLanJob = null
        activeLanServer?.close()
        activeLanServer = null
        _lanSyncState.value = _lanSyncState.value.copy(isHosting = false)
    }

    fun receiveLanSyncFromEndpoint(host: String, port: Int, syncCode: String) {
        viewModelScope.launch {
            _lanSyncState.value = _lanSyncState.value.copy(
                isReceiving = true,
                errorMessage = null,
                statusMessage = "Connecting securely to $host:$port..."
            )
            val result = com.anish18.classflow.core.sync.LanSyncManager.receiveEncryptedBackup(host, port, syncCode)
            result.onSuccess { envelope ->
                _lanSyncState.value = _lanSyncState.value.copy(
                    isReceiving = false,
                    pendingEnvelope = envelope,
                    statusMessage = "Decrypted backup from ${envelope.senderDevice}"
                )
            }.onFailure { err ->
                _lanSyncState.value = _lanSyncState.value.copy(
                    isReceiving = false,
                    errorMessage = err.message ?: "Decryption or connection failed"
                )
            }
        }
    }

    fun confirmApplyLanSync(onComplete: (Boolean) -> Unit) {
        val envelope = _lanSyncState.value.pendingEnvelope ?: return
        _lanSyncState.value = _lanSyncState.value.copy(pendingEnvelope = null)
        restoreBackup(envelope.backupPayload) { ok ->
            _lanSyncState.value = _lanSyncState.value.copy(
                statusMessage = if (ok) "Synced data from ${envelope.senderDevice}" else null,
                errorMessage = if (ok) null else "Failed importing synced backup"
            )
            onComplete(ok)
        }
    }

    fun dismissLanSyncPreview() {
        _lanSyncState.value = _lanSyncState.value.copy(pendingEnvelope = null, errorMessage = null, statusMessage = null)
    }

    override fun onCleared() {
        super.onCleared()
        stopLanSendSession()
    }

    companion object {
        const val QR_PREFIX = "CF1:"

        fun compressQrPayload(rawJson: String): String {
            return try {
                val byteOut = java.io.ByteArrayOutputStream()
                java.util.zip.GZIPOutputStream(byteOut).use { gzip ->
                    gzip.write(rawJson.toByteArray(Charsets.UTF_8))
                }
                QR_PREFIX + android.util.Base64.encodeToString(byteOut.toByteArray(), android.util.Base64.NO_WRAP or android.util.Base64.URL_SAFE)
            } catch (e: Exception) {
                rawJson
            }
        }

        fun decompressQrPayload(payload: String): String {
            val trimmed = payload.trim()
            if (trimmed.startsWith(QR_PREFIX)) {
                return try {
                    val base64Data = trimmed.removePrefix(QR_PREFIX)
                    val compressedBytes = android.util.Base64.decode(base64Data, android.util.Base64.NO_WRAP or android.util.Base64.URL_SAFE)
                    java.util.zip.GZIPInputStream(java.io.ByteArrayInputStream(compressedBytes)).bufferedReader(Charsets.UTF_8).use { it.readText() }
                } catch (e: Exception) {
                    trimmed
                }
            }
            return trimmed
        }
    }

    fun generateQRSharingPayload(onPayloadReady: (String) -> Unit) {
        viewModelScope.launch {
            try {
                val activeSem = repository.activeSemesterFlow.first() ?: repository.allSemestersFlow.first().firstOrNull()
                if (activeSem != null) {
                    val payloadStr = withContext(defaultDispatcher) {
                        val courses = repository.activeCoursesFlow.first()
                        val classes = repository.activeClassesFlow.first()
                            .filter { it.repeatMode.equals("weekly", ignoreCase = true) && !it.isExtra }
                        
                        val courseIndexMap = mutableMapOf<String, Int>()
                        val compactCourses = courses.mapIndexed { idx, c ->
                            courseIndexMap[c.id] = idx
                            listOf<Any>(
                                c.name,
                                c.shortName,
                                c.professor,
                                c.credits,
                                c.room,
                                c.color
                            )
                        }

                        val compactClasses = classes.map { cl ->
                            listOf<Any>(
                                courseIndexMap[cl.courseId] ?: 0,
                                cl.dayOfWeek,
                                cl.startTime,
                                cl.endTime,
                                cl.room ?: ""
                            )
                        }

                        val payload = mapOf(
                            "v" to 2,
                            "s" to listOf(
                                activeSem.name,
                                activeSem.startDate,
                                activeSem.endDate
                            ),
                            "c" to compactCourses,
                            "cl" to compactClasses
                        )
                        val rawJson = com.google.gson.Gson().toJson(payload)
                        compressQrPayload(rawJson)
                    }
                    onPayloadReady(payloadStr)
                }
            } catch (e: java.lang.Exception) {
                e.printStackTrace()
            }
        }
    }

    fun restoreBackup(input: String, onComplete: (Boolean) -> Unit) {
        viewModelScope.launch {
            try {
                val success = withContext(ioDispatcher) {
                    val json = decompressQrPayload(input)
                    val gson = com.google.gson.Gson()
                    val jsonObject = try {
                        gson.fromJson(json, com.google.gson.JsonObject::class.java)
                    } catch (e: Exception) {
                        null
                    } ?: return@withContext false

                    if (jsonObject.has("metadata") && jsonObject.has("checksum") && jsonObject.has("data")) {
                        // Minified, secure format with strict Checksum verification
                        val checksum = jsonObject.get("checksum").asString
                        val dataElement = jsonObject.get("data")
                        val normalizedDataJson = getNormalizedJsonString(dataElement)
                        val calculated = calculateSha256(normalizedDataJson)

                        if (checksum != calculated) {
                            android.util.Log.e("SettingsViewModel", "Checksum mismatch: expected $checksum but calculated $calculated.")
                            return@withContext false
                        }

                        val backupData = gson.fromJson(dataElement, MinifiedBackupData::class.java)
                        if (backupData != null) {
                            repository.restoreBackup(
                                backupData.sem,
                                backupData.crs,
                                backupData.cls,
                                backupData.att,
                                backupData.tsk,
                                backupData.hol ?: emptyList(),
                                backupData.exm ?: emptyList(),
                                backupData.syl ?: emptyList()
                            )
                            true
                        } else {
                            false
                        }
                    } else if (jsonObject.has("v") && jsonObject.get("v").asInt == 2 && jsonObject.has("s") && jsonObject.has("c") && jsonObject.has("cl")) {
                        // V2 Ultra-Compact Array Format
                        val activeSemId = UUID.randomUUID().toString()
                        val sArray = jsonObject.getAsJsonArray("s")
                        val semName = if (sArray.size() > 0 && !sArray[0].isJsonNull) sArray[0].asString else "Imported Semester"
                        val semStartDate = if (sArray.size() > 1 && !sArray[1].isJsonNull) sArray[1].asString else java.time.LocalDate.now().toString()
                        val semEndDate = if (sArray.size() > 2 && !sArray[2].isJsonNull) sArray[2].asString else java.time.LocalDate.now().plusMonths(4).toString()

                        val newSemester = Semester(activeSemId, semName, semStartDate, semEndDate, true)

                        val cArray = jsonObject.getAsJsonArray("c")
                        val newCourses = mutableListOf<Course>()
                        val courseIndexToIdMap = mutableMapOf<Int, String>()

                        cArray.forEachIndexed { idx, element ->
                            val cItem = element.asJsonArray
                            val newId = UUID.randomUUID().toString()
                            courseIndexToIdMap[idx] = newId

                            val cName = if (cItem.size() > 0 && !cItem[0].isJsonNull) cItem[0].asString else "Course ${idx + 1}"
                            val cShort = if (cItem.size() > 1 && !cItem[1].isJsonNull) cItem[1].asString else ""
                            val cProf = if (cItem.size() > 2 && !cItem[2].isJsonNull) cItem[2].asString else ""
                            val cCredits = if (cItem.size() > 3 && !cItem[3].isJsonNull) cItem[3].asInt else 3
                            val cRoom = if (cItem.size() > 4 && !cItem[4].isJsonNull) cItem[4].asString else ""
                            val cColor = if (cItem.size() > 5 && !cItem[5].isJsonNull) cItem[5].asString else "#0088FF"

                            newCourses.add(
                                Course(
                                    id = newId,
                                    name = cName,
                                    shortName = cShort,
                                    professor = cProf,
                                    credits = cCredits,
                                    room = cRoom,
                                    color = cColor,
                                    semesterId = activeSemId
                                )
                            )
                        }

                        val clArray = jsonObject.getAsJsonArray("cl")
                        val newClasses = mutableListOf<ClassSession>()

                        clArray.forEach { element ->
                            val clItem = element.asJsonArray
                            val cIdx = if (clItem.size() > 0 && !clItem[0].isJsonNull) clItem[0].asInt else 0
                            val targetCourseId = courseIndexToIdMap[cIdx] ?: (newCourses.firstOrNull()?.id ?: "")

                            val day = if (clItem.size() > 1 && !clItem[1].isJsonNull) clItem[1].asString else "Monday"
                            val start = if (clItem.size() > 2 && !clItem[2].isJsonNull) clItem[2].asString else "09:00"
                            val end = if (clItem.size() > 3 && !clItem[3].isJsonNull) clItem[3].asString else "10:00"
                            val room = if (clItem.size() > 4 && !clItem[4].isJsonNull && clItem[4].asString.isNotBlank()) clItem[4].asString else null

                            newClasses.add(
                                ClassSession(
                                    id = UUID.randomUUID().toString(),
                                    courseId = targetCourseId,
                                    dayOfWeek = day,
                                    startTime = start,
                                    endTime = end,
                                    room = room,
                                    semesterId = activeSemId
                                )
                            )
                        }

                        repository.importSharedSemester(
                            semester = newSemester,
                            courses = newCourses,
                            classes = newClasses
                        )
                        true
                    } else if (jsonObject.has("s") && jsonObject.has("c") && jsonObject.has("cl")) {
                        // V1 Object Format (Backward Compatible)
                        val activeSemId = UUID.randomUUID().toString()
                        val sObj = if (jsonObject.get("s").isJsonObject) jsonObject.getAsJsonObject("s") else null
                        val semName = sObj?.get("n")?.takeIf { !it.isJsonNull }?.asString ?: "Imported Semester"
                        val semStartDate = sObj?.get("sd")?.takeIf { !it.isJsonNull }?.asString ?: java.time.LocalDate.now().toString()
                        val semEndDate = sObj?.get("ed")?.takeIf { !it.isJsonNull }?.asString ?: java.time.LocalDate.now().plusMonths(4).toString()

                        val newSemester = Semester(activeSemId, semName, semStartDate, semEndDate, true)

                        val cArray = jsonObject.getAsJsonArray("c")
                        val newCourses = mutableListOf<Course>()
                        val courseIdMap = mutableMapOf<String, String>()

                        cArray.forEach { element ->
                            val cObj = element.asJsonObject
                            val oldId = cObj.get("id")?.takeIf { !it.isJsonNull }?.asString ?: UUID.randomUUID().toString()
                            val newId = UUID.randomUUID().toString()
                            courseIdMap[oldId] = newId

                            newCourses.add(Course(
                                id = newId,
                                name = cObj.get("n")?.takeIf { !it.isJsonNull }?.asString ?: "Course",
                                shortName = cObj.get("sn")?.takeIf { !it.isJsonNull }?.asString ?: "",
                                professor = cObj.get("p")?.takeIf { !it.isJsonNull }?.asString ?: "",
                                credits = cObj.get("cr")?.takeIf { !it.isJsonNull }?.asInt ?: 3,
                                room = cObj.get("r")?.takeIf { !it.isJsonNull }?.asString ?: "",
                                color = cObj.get("co")?.takeIf { !it.isJsonNull }?.asString ?: "#0088FF",
                                semesterId = activeSemId
                            ))
                        }

                        val clArray = jsonObject.getAsJsonArray("cl")
                        val newClasses = mutableListOf<ClassSession>()

                        clArray.forEach { element ->
                            val clObj = element.asJsonObject
                            val oldCourseId = clObj.get("ci")?.takeIf { !it.isJsonNull }?.asString ?: ""
                            val newCourseId = courseIdMap[oldCourseId] ?: (newCourses.firstOrNull()?.id ?: oldCourseId)

                            newClasses.add(ClassSession(
                                id = UUID.randomUUID().toString(),
                                courseId = newCourseId,
                                dayOfWeek = clObj.get("d")?.takeIf { !it.isJsonNull }?.asString ?: "Monday",
                                startTime = clObj.get("st")?.takeIf { !it.isJsonNull }?.asString ?: "09:00",
                                endTime = clObj.get("et")?.takeIf { !it.isJsonNull }?.asString ?: "10:00",
                                room = clObj.get("r")?.takeIf { !it.isJsonNull && it.asString.isNotBlank() }?.asString,
                                semesterId = activeSemId
                            ))
                        }

                        repository.importSharedSemester(
                            semester = newSemester,
                            courses = newCourses,
                            classes = newClasses
                        )
                        true
                    } else if (jsonObject.has("semesters") && jsonObject.has("courses")) {
                        // Cross-platform iOS DatabaseSnapshot JSON compatibility
                        fun parseList(arrName: String) = if (jsonObject.has(arrName) && jsonObject.get(arrName).isJsonArray) {
                            jsonObject.getAsJsonArray(arrName)
                        } else null

                        val semList = mutableListOf<Semester>()
                        parseList("semesters")?.forEach { el ->
                            val o = el.asJsonObject
                            semList.add(
                                Semester(
                                    id = o.get("id")?.asString ?: UUID.randomUUID().toString(),
                                    name = o.get("name")?.asString ?: "Semester",
                                    startDate = o.get("startDate")?.asString ?: java.time.LocalDate.now().toString(),
                                    endDate = o.get("endDate")?.asString ?: java.time.LocalDate.now().plusMonths(4).toString(),
                                    isActive = o.get("isActive")?.asBoolean ?: false
                                )
                            )
                        }

                        val courseList = mutableListOf<Course>()
                        parseList("courses")?.forEach { el ->
                            val o = el.asJsonObject
                            courseList.add(
                                Course(
                                    id = o.get("id")?.asString ?: UUID.randomUUID().toString(),
                                    name = o.get("name")?.asString ?: "Course",
                                    shortName = o.get("shortName")?.asString ?: "",
                                    professor = o.get("professor")?.asString ?: "",
                                    credits = o.get("credits")?.asInt ?: 3,
                                    room = o.get("room")?.asString ?: "",
                                    color = o.get("color")?.asString ?: o.get("colorHex")?.asString ?: "#0A84FF",
                                    semesterId = o.get("semesterId")?.takeIf { !it.isJsonNull }?.asString,
                                    minAttendanceRequirement = o.get("minAttendanceRequirement")?.takeIf { !it.isJsonNull }?.asInt,
                                    professorEmail = o.get("professorEmail")?.takeIf { !it.isJsonNull }?.asString,
                                    professorPhone = o.get("professorPhone")?.takeIf { !it.isJsonNull }?.asString,
                                    syllabusUrl = o.get("syllabusUrl")?.takeIf { !it.isJsonNull }?.asString,
                                    notes = o.get("notes")?.takeIf { !it.isJsonNull }?.asString
                                )
                            )
                        }

                        val classList = mutableListOf<ClassSession>()
                        parseList("classes")?.forEach { el ->
                            val o = el.asJsonObject
                            classList.add(
                                ClassSession(
                                    id = o.get("id")?.asString ?: UUID.randomUUID().toString(),
                                    courseId = o.get("courseId")?.asString ?: "",
                                    dayOfWeek = o.get("dayOfWeek")?.asString ?: "Monday",
                                    startTime = o.get("startTime")?.asString ?: "09:00",
                                    endTime = o.get("endTime")?.asString ?: "09:50",
                                    room = o.get("room")?.takeIf { !it.isJsonNull }?.asString,
                                    semesterId = o.get("semesterId")?.takeIf { !it.isJsonNull }?.asString,
                                    buildingBlock = o.get("buildingBlock")?.takeIf { !it.isJsonNull }?.asString,
                                    floor = o.get("floor")?.takeIf { !it.isJsonNull }?.asString,
                                    isExtra = o.get("isExtra")?.asBoolean ?: false,
                                    extraDate = o.get("extraDate")?.takeIf { !it.isJsonNull }?.asString,
                                    repeatMode = o.get("repeatMode")?.asString ?: "weekly"
                                )
                            )
                        }

                        val attList = mutableListOf<Attendance>()
                        (parseList("attendances") ?: parseList("attendance"))?.forEach { el ->
                            val o = el.asJsonObject
                            attList.add(
                                Attendance(
                                    id = o.get("id")?.asString ?: UUID.randomUUID().toString(),
                                    classId = o.get("classId")?.asString ?: "",
                                    courseId = o.get("courseId")?.asString ?: "",
                                    date = o.get("date")?.asString ?: "",
                                    status = o.get("status")?.asString ?: "present",
                                    markedAt = o.get("markedAt")?.takeIf { !it.isJsonNull }?.asString ?: java.time.Instant.now().toString(),
                                    notes = o.get("notes")?.takeIf { !it.isJsonNull }?.asString,
                                    shiftedToDate = o.get("shiftedToDate")?.takeIf { !it.isJsonNull }?.asString,
                                    shiftedStartTime = o.get("shiftedStartTime")?.takeIf { !it.isJsonNull }?.asString,
                                    shiftedEndTime = o.get("shiftedEndTime")?.takeIf { !it.isJsonNull }?.asString,
                                    shiftedRoom = o.get("shiftedRoom")?.takeIf { !it.isJsonNull }?.asString
                                )
                            )
                        }

                        val taskList = mutableListOf<Task>()
                        parseList("tasks")?.forEach { el ->
                            val o = el.asJsonObject
                            taskList.add(
                                Task(
                                    id = o.get("id")?.asString ?: UUID.randomUUID().toString(),
                                    courseId = o.get("courseId")?.takeIf { !it.isJsonNull }?.asString,
                                    title = o.get("title")?.asString ?: "Task",
                                    description = o.get("description")?.takeIf { !it.isJsonNull }?.asString,
                                    dueDate = o.get("dueDate")?.takeIf { !it.isJsonNull }?.asString,
                                    dueTime = o.get("dueTime")?.takeIf { !it.isJsonNull }?.asString,
                                    priority = o.get("priority")?.asString ?: "medium",
                                    status = o.get("status")?.asString ?: "pending",
                                    createdAt = o.get("createdAt")?.asString ?: java.time.Instant.now().toString()
                                )
                            )
                        }

                        val holList = mutableListOf<Holiday>()
                        parseList("holidays")?.forEach { el ->
                            val o = el.asJsonObject
                            holList.add(
                                Holiday(
                                    id = o.get("id")?.asString ?: UUID.randomUUID().toString(),
                                    date = o.get("date")?.asString ?: "",
                                    reason = o.get("reason")?.asString ?: "Holiday",
                                    isAcademic = o.get("isAcademic")?.asBoolean ?: true
                                )
                            )
                        }

                        val examList = mutableListOf<Exam>()
                        parseList("exams")?.forEach { el ->
                            val o = el.asJsonObject
                            val semId = o.get("semesterId")?.takeIf { !it.isJsonNull }?.asString
                                ?: semList.firstOrNull { it.isActive }?.id
                                ?: semList.firstOrNull()?.id
                                ?: ""
                            if (semId.isNotBlank()) {
                                examList.add(
                                    Exam(
                                        title = o.get("title")?.asString ?: "Exam",
                                        examType = o.get("examType")?.asString ?: "Midterm",
                                        courseId = o.get("courseId")?.takeIf { !it.isJsonNull }?.asString,
                                        examDate = o.get("examDate")?.asString ?: java.time.LocalDate.now().toString(),
                                        examTime = o.get("examTime")?.asString ?: "09:00",
                                        location = o.get("location")?.takeIf { !it.isJsonNull }?.asString,
                                        notes = o.get("notes")?.takeIf { !it.isJsonNull }?.asString,
                                        semesterId = semId,
                                        reminderMinutesBefore = o.get("reminderMinutesBefore")?.asInt ?: 60,
                                        isCompleted = o.get("isCompleted")?.asBoolean ?: false
                                    )
                                )
                            }
                        }

                        val syllabusList = mutableListOf<SyllabusTopic>()
                        (parseList("syllabusTopics") ?: parseList("syl"))?.forEach { el ->
                            val o = el.asJsonObject
                            val cId = o.get("courseId")?.asString ?: ""
                            if (cId.isNotBlank()) {
                                syllabusList.add(
                                    SyllabusTopic(
                                        id = o.get("id")?.asString ?: UUID.randomUUID().toString(),
                                        courseId = cId,
                                        unitTitle = o.get("unitTitle")?.asString ?: "Unit 1",
                                        topicTitle = o.get("topicTitle")?.asString ?: "Topic",
                                        isCompleted = o.get("isCompleted")?.asBoolean ?: false,
                                        linkedExamId = o.get("linkedExamId")?.takeIf { !it.isJsonNull }?.asString,
                                        estimatedMinutes = o.get("estimatedMinutes")?.asInt ?: 45,
                                        sortOrder = o.get("sortOrder")?.asInt ?: 0
                                    )
                                )
                            }
                        }

                        repository.restoreBackup(
                            semList,
                            courseList,
                            classList,
                            attList,
                            taskList,
                            holList,
                            examList,
                            syllabusList
                        )
                        true
                    } else {
                        false
                    }
                }
                onComplete(success)
            } catch (e: java.lang.Exception) {
                e.printStackTrace()
                onComplete(false)
            }
        }
    }

    fun exportIcsCalendar(
        selectedCourseIds: Set<String>? = null,
        onExportReady: (String) -> Unit
    ) {
        viewModelScope.launch {
            try {
                val icsText = withContext(defaultDispatcher) {
                    val classes = repository.allClassesFlow.first()
                    val courses = repository.allCoursesFlow.first()
                    val semesters = repository.allSemestersFlow.first()
                    val holidays = repository.allHolidaysFlow.first()
                    val activeSem = repository.activeSemesterFlow.first()

                    val dtfDate = java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd")
                    val nowUtc = java.time.ZonedDateTime.now(java.time.ZoneOffset.UTC)
                        .format(java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'"))

                    val sb = java.lang.StringBuilder()
                    sb.append("BEGIN:VCALENDAR\r\n")
                    sb.append("VERSION:2.0\r\n")
                    sb.append("PRODID:-//ClassFlow//UniTimetable//EN\r\n")
                    sb.append("CALSCALE:GREGORIAN\r\n")
                    sb.append("METHOD:PUBLISH\r\n")
                    sb.append("X-WR-CALNAME:ClassFlow Timetable\r\n")

                    val filteredClasses = if (!selectedCourseIds.isNullOrEmpty()) {
                        classes.filter { it.courseId in selectedCourseIds }
                    } else {
                        classes
                    }

                    filteredClasses.forEach { session ->
                        val course = courses.find { it.id == session.courseId }
                        val semester = semesters.find { it.id == (session.semesterId ?: course?.semesterId) } ?: activeSem

                        val semStart = try {
                            if (!semester?.startDate.isNullOrEmpty()) java.time.LocalDate.parse(semester?.startDate) else java.time.LocalDate.now()
                        } catch (e: Exception) {
                            java.time.LocalDate.now()
                        }
                        val semEnd = try {
                            if (!semester?.endDate.isNullOrEmpty()) java.time.LocalDate.parse(semester?.endDate) else semStart.plusMonths(4)
                        } catch (e: Exception) {
                            semStart.plusMonths(4)
                        }

                        val targetDay = when (session.dayOfWeek.lowercase().trim()) {
                            "monday" -> java.time.DayOfWeek.MONDAY
                            "tuesday" -> java.time.DayOfWeek.TUESDAY
                            "wednesday" -> java.time.DayOfWeek.WEDNESDAY
                            "thursday" -> java.time.DayOfWeek.THURSDAY
                            "friday" -> java.time.DayOfWeek.FRIDAY
                            "saturday" -> java.time.DayOfWeek.SATURDAY
                            "sunday" -> java.time.DayOfWeek.SUNDAY
                            else -> java.time.DayOfWeek.MONDAY
                        }

                        val dayAbbr = when (targetDay) {
                            java.time.DayOfWeek.MONDAY -> "MO"
                            java.time.DayOfWeek.TUESDAY -> "TU"
                            java.time.DayOfWeek.WEDNESDAY -> "WE"
                            java.time.DayOfWeek.THURSDAY -> "TH"
                            java.time.DayOfWeek.FRIDAY -> "FR"
                            java.time.DayOfWeek.SATURDAY -> "SA"
                            java.time.DayOfWeek.SUNDAY -> "SU"
                        }

                        // Calculate the FIRST occurrence of this day of the week on or after semStart
                        var firstOccur = semStart
                        while (firstOccur.dayOfWeek != targetDay) {
                            firstOccur = firstOccur.plusDays(1)
                        }

                        fun formatTime(tStr: String): String {
                            val parts = tStr.split(":")
                            val h = parts.getOrNull(0)?.toIntOrNull() ?: 9
                            val m = parts.getOrNull(1)?.toIntOrNull() ?: 0
                            return String.format(java.util.Locale.US, "%02d%02d00", h, m)
                        }

                        val startFormatted = formatTime(session.startTime)
                        val endFormatted = formatTime(session.endTime)
                        val startDateStr = firstOccur.format(dtfDate)
                        val untilDateStr = semEnd.format(dtfDate)

                        val summary = if (!course?.shortName.isNullOrEmpty()) {
                            "${course?.name} (${course?.shortName})"
                        } else {
                            course?.name ?: "Class"
                        }
                        val location = session.room ?: course?.room ?: ""

                        sb.append("BEGIN:VEVENT\r\n")
                        sb.append("UID:classflow_${session.id}_${startDateStr}@classflow\r\n")
                        sb.append("DTSTAMP:$nowUtc\r\n")
                        sb.append("SUMMARY:$summary\r\n")
                        if (location.isNotBlank()) {
                            sb.append("LOCATION:$location\r\n")
                        }

                        // Map Course Hex Color for Google & Apple Calendar
                        val courseColor = course?.color ?: "#0083B3"
                        sb.append("COLOR:$courseColor\r\n")
                        sb.append("X-APPLE-CALENDAR-COLOR:$courseColor\r\n")

                        // Build rich event description
                        val descLines = mutableListOf<String>()
                        descLines.add("Course: ${course?.name ?: "Class"}")
                        if (!course?.professor.isNullOrEmpty()) descLines.add("Professor: ${course?.professor}")
                        if (!course?.professorEmail.isNullOrEmpty()) descLines.add("Email: ${course?.professorEmail}")
                        if (!course?.professorPhone.isNullOrEmpty()) descLines.add("Phone: ${course?.professorPhone}")
                        if (location.isNotBlank()) descLines.add("Room: $location")
                        if (course?.credits != null) descLines.add("Credits: ${course.credits}")
                        if (course?.minAttendanceRequirement != null) descLines.add("Min Attendance Requirement: ${course.minAttendanceRequirement}%")
                        if (!course?.syllabusUrl.isNullOrEmpty()) descLines.add("Syllabus: ${course?.syllabusUrl}")
                        if (!course?.notes.isNullOrEmpty()) descLines.add("Notes: ${course?.notes}")

                        val descStr = descLines.joinToString("\\n")
                        sb.append("DESCRIPTION:$descStr\r\n")

                        sb.append("DTSTART:${startDateStr}T$startFormatted\r\n")
                        sb.append("DTEND:${startDateStr}T$endFormatted\r\n")
                        sb.append("RRULE:FREQ=WEEKLY;BYDAY=$dayAbbr;UNTIL=${untilDateStr}T235959Z\r\n")

                        // Add EXDATE exclusions for University Holidays
                        val sessionHolidays = holidays.filter { h ->
                            try {
                                val hDate = java.time.LocalDate.parse(h.date)
                                !hDate.isBefore(semStart) && !hDate.isAfter(semEnd) && hDate.dayOfWeek == targetDay
                            } catch (e: Exception) {
                                false
                            }
                        }
                        sessionHolidays.forEach { h ->
                            try {
                                val hDateStr = java.time.LocalDate.parse(h.date).format(dtfDate)
                                sb.append("EXDATE:${hDateStr}T$startFormatted\r\n")
                            } catch (_: Exception) {}
                        }

                        // 15-minute advance notification alarm for Google Calendar / Apple Calendar
                        sb.append("BEGIN:VALARM\r\n")
                        sb.append("TRIGGER:-PT15M\r\n")
                        sb.append("ACTION:DISPLAY\r\n")
                        sb.append("DESCRIPTION:Class Reminder: $summary\r\n")
                        sb.append("END:VALARM\r\n")

                        sb.append("END:VEVENT\r\n")
                    }

                    sb.append("END:VCALENDAR\r\n")
                    sb.toString()
                }
                onExportReady(icsText)
            } catch (e: java.lang.Exception) {
                e.printStackTrace()
            }
        }
    }
}
