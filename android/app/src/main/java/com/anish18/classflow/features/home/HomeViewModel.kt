package com.anish18.classflow.features.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.anish18.classflow.core.data.model.Attendance
import com.anish18.classflow.core.data.model.ClassSession
import com.anish18.classflow.core.data.model.Course
import com.anish18.classflow.core.data.model.Semester
import com.anish18.classflow.core.data.model.isActiveOnDate
import com.anish18.classflow.core.data.model.parseMarkedAtEpochMillis
import com.anish18.classflow.core.data.repository.TimetableRepository
import com.anish18.classflow.core.data.util.normalizeDay
import android.content.Context
import android.widget.Toast
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.*
import java.time.format.TextStyle
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.Locale
import com.anish18.classflow.core.data.repository.ExamRepository
import com.anish18.classflow.core.data.model.Exam
import com.anish18.classflow.core.data.model.Task
import java.time.Instant
import javax.inject.Inject
import com.anish18.classflow.core.alarm.AlarmScheduler
import com.anish18.classflow.core.designsystem.components.GlobalUndoManager

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val repository: TimetableRepository,
    private val examRepository: ExamRepository,
    private val undoManager: GlobalUndoManager,
    @ApplicationContext private val context: Context
) : ViewModel() {

    private val _toastMessage = MutableSharedFlow<String>()
    val toastMessage = _toastMessage.asSharedFlow()

    init {
        // Run duplicate-data cleanup exactly once per ViewModel lifetime.
        // Using .first() avoids re-running this expensive scan on every subsequent
        // semester change (which the previous collectLatest pattern would trigger).
        viewModelScope.launch {
            try {
                val semester = repository.activeSemesterFlow.filterNotNull().first()

                // 1. Clean up duplicate class sessions matching room/location/repeatMode/extraDate
                val classesInSem = repository.getClassesBySemester(semester.id)
                val groupedClasses = classesInSem.groupBy {
                    listOf(
                        it.courseId,
                        it.dayOfWeek.normalizeDay().lowercase(),
                        it.startTime,
                        it.endTime,
                        it.room.orEmpty().trim().lowercase(),
                        it.buildingBlock.orEmpty().trim().lowercase(),
                        it.floor.orEmpty().trim().lowercase(),
                        it.isExtra.toString(),
                        it.repeatMode.lowercase(),
                        it.extraDate ?: ""
                    ).joinToString("|")
                }
                val allAttSnapshot = repository.allAttendanceFlow.first()
                groupedClasses.forEach { (_, sessions) ->
                    if (sessions.size > 1) {
                        val canonical = sessions.first()
                        for (i in 1 until sessions.size) {
                            val dup = sessions[i]
                            // Remap any attendance referencing the duplicate session onto canonical
                            allAttSnapshot.filter { it.classId == dup.id }.forEach { att ->
                                repository.updateAttendance(att.copy(classId = canonical.id))
                            }
                            AlarmScheduler.cancelClassSessionAlarm(context, dup.id)
                            repository.deleteClass(dup)
                        }
                    }
                }

                // 2. Clean up duplicate attendance records for the same non-null class and date
                val allAttendance = repository.allAttendanceFlow.first()
                val groupedAtt = allAttendance.filter { it.classId != null }.groupBy { Pair(it.classId, it.date) }
                groupedAtt.forEach { (_, records) ->
                    if (records.size > 1) {
                        val sorted = records.sortedByDescending { parseMarkedAtEpochMillis(it.markedAt) }
                        for (i in 1 until sorted.size) {
                            repository.deleteAttendance(sorted[i])
                        }
                    }
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                android.util.Log.w("HomeViewModel", "Duplicate cleanup failed: ${e.javaClass.simpleName}")
            }
        }
    }

    val activeSemester: StateFlow<Semester?> = repository.activeSemesterFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val courses: StateFlow<List<Course>> = repository.activeCoursesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val classes: StateFlow<List<ClassSession>> = repository.activeClassesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val attendance: StateFlow<List<Attendance>> = repository.allAttendanceFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allAttachments: StateFlow<List<com.anish18.classflow.core.data.model.CourseAttachment>> = repository.allAttachmentsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val tasks: StateFlow<List<com.anish18.classflow.core.data.model.Task>> = combine(
        repository.allTasksFlow,
        courses,
        activeSemester
    ) { allTasks, activeCourses, sem ->
        if (sem == null) return@combine emptyList()
        val courseIds = activeCourses.map { it.id }.toHashSet()
        allTasks.filter { it.courseId == null || it.courseId in courseIds }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val exams: StateFlow<List<Exam>> = repository.activeSemesterFlow.flatMapLatest { sem ->
        if (sem == null) flowOf(emptyList()) else examRepository.getExamsForSemester(sem.id)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val holidays: StateFlow<List<com.anish18.classflow.core.data.model.Holiday>> = repository.allHolidaysFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _selectedDate = MutableStateFlow(LocalDate.now())
    val selectedDate: StateFlow<LocalDate> = _selectedDate.asStateFlow()

    private val _currentWeekStart = MutableStateFlow(
        calculateSunday(LocalDate.now())
    )
    val currentWeekStart: StateFlow<LocalDate> = _currentWeekStart.asStateFlow()

    val classesForSelectedDate: StateFlow<List<ClassSession>> = combine(
        selectedDate,
        classes,
        attendance,
        activeSemester
    ) { date, classList, attendanceList, sem ->
        if (sem != null) {
            val semStart = runCatching { LocalDate.parse(sem.startDate) }.getOrNull()
            val semEnd = runCatching { LocalDate.parse(sem.endDate) }.getOrNull()
            if ((semStart != null && date.isBefore(semStart)) || (semEnd != null && date.isAfter(semEnd))) {
                return@combine emptyList()
            }
        }
        val dateStr = date.toString()
        val shiftedAwayIds = attendanceList
            .filter { it.status == "shifted" && it.date == dateStr }
            .mapNotNull { it.classId }
            .toHashSet()

        // 1. Active sessions on this specific date (excluding sessions shifted away)
        val regularClasses = classList.filter {
            it.isActiveOnDate(date) && it.id !in shiftedAwayIds
        }

        // 2. Class sessions shifted ONTO this selected date
        val shiftedClasses = attendanceList.filter { it.status == "shifted" && it.shiftedToDate == dateStr }
            .mapNotNull { attRecord ->
                val originalSession = classList.find { it.id == attRecord.classId } ?: return@mapNotNull null
                val shiftedDay = date.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.US)

                originalSession.copy(
                    dayOfWeek = shiftedDay,
                    startTime = attRecord.shiftedStartTime ?: originalSession.startTime,
                    endTime = attRecord.shiftedEndTime ?: originalSession.endTime,
                    room = attRecord.shiftedRoom ?: originalSession.room
                )
            }

        val regularIds = regularClasses.map { it.id }.toHashSet()
        (regularClasses + shiftedClasses.filter { it.id !in regularIds || it.startTime != regularClasses.firstOrNull { r -> r.id == it.id }?.startTime })
            .sortedBy { it.startTime }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private fun calculateSunday(date: LocalDate): LocalDate {
        val offset = date.dayOfWeek.value % 7
        return date.minusDays(offset.toLong())
    }

    fun selectDate(date: LocalDate) {
        _selectedDate.value = date
        val startOfWeek = calculateSunday(date)
        if (startOfWeek != _currentWeekStart.value) {
            _currentWeekStart.value = startOfWeek
        }
    }

    fun selectToday() {
        selectDate(LocalDate.now())
    }

    fun navigateWeek(weeksOffset: Long) {
        val newWeekStart = _currentWeekStart.value.plusWeeks(weeksOffset)
        _currentWeekStart.value = newWeekStart
        _selectedDate.value = _selectedDate.value.plusWeeks(weeksOffset)
    }

    fun addClassSession(courseId: String, dayOfWeek: String, startTime: String, endTime: String, room: String, semesterId: String) {
        viewModelScope.launch {
            repository.insertClass(
                ClassSession(
                    id = java.util.UUID.randomUUID().toString(),
                    courseId = courseId,
                    dayOfWeek = dayOfWeek,
                    startTime = startTime,
                    endTime = endTime,
                    room = room,
                    semesterId = semesterId
                )
            )
        }
    }

    fun deleteClassSession(classSession: ClassSession) {
        viewModelScope.launch {
            AlarmScheduler.cancelClassSessionAlarm(context, classSession.id)
            repository.deleteClass(classSession)
        }
    }

    fun markAttendance(classId: String, courseId: String, date: String, status: String, notes: String? = null) {
        viewModelScope.launch {
            val existing = repository.getAttendanceForClassAndDate(classId, date)
            if (existing != null) {
                // Use upsert for semantically correct update-or-insert.
                repository.upsertAttendance(
                    existing.copy(
                        status = status,
                        notes = notes ?: existing.notes,
                        markedAt = java.time.Instant.now().toString()
                    )
                )
            } else {
                repository.upsertAttendance(
                    Attendance(
                        id = java.util.UUID.randomUUID().toString(),
                        classId = classId,
                        courseId = courseId,
                        date = date,
                        status = status,
                        notes = notes,
                        markedAt = java.time.Instant.now().toString()
                    )
                )
            }
        }
    }

    fun saveAttendanceNote(classId: String, @Suppress("UNUSED_PARAMETER") courseId: String, date: String, note: String) {
        viewModelScope.launch {
            val existing = repository.getAttendanceForClassAndDate(classId, date)
            if (existing != null) {
                // Only update the note on an already-marked record — do not change the status.
                repository.upsertAttendance(
                    existing.copy(
                        notes = note.ifEmpty { null },
                        markedAt = java.time.Instant.now().toString()
                    )
                )
            }
            // If no attendance record exists yet, we intentionally do nothing.
            // Creating an 'absent' record just because a note was typed is misleading
            // and negatively skews the attendance percentage.
        }
    }

    fun removeAttendance(classId: String, date: String) {
        viewModelScope.launch {
            val existing = repository.getAttendanceForClassAndDate(classId, date)
            if (existing != null) {
                repository.deleteAttendance(existing)
                undoManager.triggerUndo("Attendance reset") {
                    repository.insertAttendance(existing)
                }
            }
        }
    }

    fun shiftClassSession(
        classSession: ClassSession,
        originalDate: LocalDate,
        newDate: LocalDate,
        startTime: String,
        endTime: String,
        room: String
    ) {
        viewModelScope.launch {
            val allAttendance = repository.getAttendanceForCourse(classSession.courseId)
            val parentRecord = allAttendance.find {
                it.classId == classSession.id && it.shiftedToDate == originalDate.toString() && it.status == "shifted"
            }

            if (parentRecord != null) {
                val matchesOriginalSchedule = newDate.toString() == parentRecord.date &&
                    startTime == classSession.startTime &&
                    endTime == classSession.endTime &&
                    room == (classSession.room ?: "")
                if (matchesOriginalSchedule) {
                    repository.deleteAttendance(parentRecord)
                } else {
                    val updatedParent = parentRecord.copy(
                        shiftedToDate = newDate.toString(),
                        shiftedStartTime = startTime,
                        shiftedEndTime = endTime,
                        shiftedRoom = room,
                        markedAt = java.time.Instant.now().toString()
                    )
                    repository.insertAttendance(updatedParent)
                }

                val originalDateRecord = allAttendance.find {
                    it.classId == classSession.id && it.date == originalDate.toString() && it.status != "shifted"
                }
                if (originalDateRecord != null) {
                    repository.deleteAttendance(originalDateRecord)
                }
            } else {
                    val existing = repository.getAttendanceForClassAndDate(classSession.id, originalDate.toString())
                    val attendanceRecord = existing?.copy(
                        status = "shifted",
                        shiftedToDate = newDate.toString(),
                        shiftedStartTime = startTime,
                        shiftedEndTime = endTime,
                        shiftedRoom = room,
                        markedAt = java.time.Instant.now().toString()
                    ) ?: Attendance(
                        id = java.util.UUID.randomUUID().toString(),
                        classId = classSession.id,
                        courseId = classSession.courseId,
                        date = originalDate.toString(),
                        status = "shifted",
                        shiftedToDate = newDate.toString(),
                        shiftedStartTime = startTime,
                        shiftedEndTime = endTime,
                        shiftedRoom = room,
                        markedAt = java.time.Instant.now().toString()
                    )
                repository.insertAttendance(attendanceRecord)
            }
        }
    }

    fun restoreShiftClassSession(classSession: ClassSession, targetDate: LocalDate) {
        viewModelScope.launch {
            val dateStr = targetDate.toString()
            val allAttendance = repository.getAttendanceForCourse(classSession.courseId)

            // 1. Delete records shifted TO targetDate
            val shiftedToRecords = allAttendance.filter {
                it.classId == classSession.id && it.shiftedToDate == dateStr && it.status == "shifted"
            }
            shiftedToRecords.forEach { repository.deleteAttendance(it) }

            // 2. Delete records shifted AWAY from targetDate
            val shiftedFromRecords = allAttendance.filter {
                it.classId == classSession.id && it.date == dateStr && it.status == "shifted"
            }
            shiftedFromRecords.forEach { repository.deleteAttendance(it) }
        }
    }

    fun addAttachmentForSession(courseId: String, fileUri: android.net.Uri, context: android.content.Context, date: String, time: String) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            try {
                var rawName = "attachment"
                context.contentResolver.query(
                    fileUri,
                    arrayOf(android.provider.OpenableColumns.DISPLAY_NAME),
                    null,
                    null,
                    null
                )?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIndex = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                        if (nameIndex != -1 && !cursor.isNull(nameIndex)) {
                            rawName = cursor.getString(nameIndex) ?: "attachment"
                        }
                    }
                }

                val stored = com.anish18.classflow.core.data.util.AttachmentStorage.copyUriToCourseStorage(
                    context = context.applicationContext,
                    courseId = courseId,
                    sourceUri = fileUri,
                    untrustedFileName = rawName
                ).getOrElse {
                    _toastMessage.emit(it.message ?: "Unable to save attachment")
                    return@launch
                }

                val attachment = com.anish18.classflow.core.data.model.CourseAttachment(
                    id = java.util.UUID.randomUUID().toString(),
                    courseId = courseId,
                    fileName = stored.fileName,
                    localPath = stored.localPath,
                    fileType = stored.fileType,
                    attachedDate = date,
                    attachedTime = time
                )
                repository.insertAttachment(attachment)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                android.util.Log.w("HomeViewModel", "Attachment import failed: ${e.javaClass.simpleName}")
                _toastMessage.emit("Failed to save attachment.")
            }
        }
    }

    fun deleteAttachment(attachment: com.anish18.classflow.core.data.model.CourseAttachment) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            try {
                // Delete DB row first so a DB error never leaves a dangling reference
                repository.deleteAttachment(attachment)
                com.anish18.classflow.core.data.util.AttachmentStorage.deleteAttachmentFile(
                    context,
                    attachment.localPath
                )
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                android.util.Log.w("HomeViewModel", "Attachment delete failed: ${e.javaClass.simpleName}")
            }
        }
    }

    fun addHoliday(date: String, reason: String, isAcademic: Boolean = true) {
        viewModelScope.launch {
            repository.addHoliday(date, reason, isAcademic)
        }
    }

    fun updateHoliday(holiday: com.anish18.classflow.core.data.model.Holiday) {
        viewModelScope.launch {
            repository.insertHoliday(holiday)
        }
    }

    fun removeHoliday(holiday: com.anish18.classflow.core.data.model.Holiday) {
        viewModelScope.launch {
            repository.removeHoliday(holiday)
        }
    }

    fun toggleTaskStatus(task: Task) {
        viewModelScope.launch {
            val updatedTask = if (task.status.equals("pending", ignoreCase = true)) {
                AlarmScheduler.cancelTaskAlarm(context, task.id)
                task.copy(status = "completed", completedAt = Instant.now().toString())
            } else {
                task.copy(status = "pending", completedAt = null)
            }
            repository.updateTask(updatedTask)
        }
    }

    fun deleteTask(task: Task) {
        viewModelScope.launch {
            AlarmScheduler.cancelTaskAlarm(context, task.id)
            repository.deleteTask(task)
            undoManager.triggerUndo("Task deleted") {
                repository.insertTask(task)
            }
        }
    }

    fun updateTask(
        task: Task,
        title: String,
        description: String?,
        courseId: String?,
        dueDate: String?,
        dueTime: String?,
        priority: String = task.priority
    ) {
        viewModelScope.launch {
            val updatedTask = task.copy(
                title = title.trim(),
                description = description?.trim()?.ifEmpty { null },
                courseId = courseId,
                dueDate = dueDate?.ifEmpty { null },
                dueTime = dueTime?.ifEmpty { null },
                priority = priority
            )
            repository.updateTask(updatedTask)
        }
    }

    fun updateExam(exam: Exam) {
        viewModelScope.launch {
            examRepository.updateExam(exam)
        }
    }

    fun toggleExamCompleted(exam: Exam) {
        viewModelScope.launch {
            val newCompleted = !exam.isCompleted
            if (newCompleted) {
                AlarmScheduler.cancelExamAlarm(context, exam.id)
            }
            examRepository.updateExam(exam.copy(isCompleted = newCompleted))
        }
    }

    fun deleteExam(exam: Exam) {
        viewModelScope.launch {
            AlarmScheduler.cancelExamAlarm(context, exam.id)
            examRepository.deleteExam(exam)
            undoManager.triggerUndo("Exam deleted") {
                examRepository.addExam(exam)
            }
        }
    }
}
