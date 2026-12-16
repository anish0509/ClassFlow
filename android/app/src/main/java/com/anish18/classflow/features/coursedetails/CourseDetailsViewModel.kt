package com.anish18.classflow.features.coursedetails

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.anish18.classflow.core.data.model.Attendance
import com.anish18.classflow.core.data.model.ClassSession
import com.anish18.classflow.core.data.model.Course
import com.anish18.classflow.core.data.model.Exam
import com.anish18.classflow.core.data.model.Semester
import com.anish18.classflow.core.data.repository.ExamRepository
import com.anish18.classflow.core.data.repository.TimetableRepository
import android.content.Context
import android.widget.Toast
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject
import com.anish18.classflow.core.alarm.AlarmScheduler
import com.anish18.classflow.core.designsystem.components.GlobalUndoManager

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class CourseDetailsViewModel @Inject constructor(
    private val repository: TimetableRepository,
    private val examRepository: ExamRepository,
    private val undoManager: GlobalUndoManager,
    @ApplicationContext private val context: Context,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val _toastMessage = MutableSharedFlow<String>()
    val toastMessage = _toastMessage.asSharedFlow()

    private val courseIdFlow = MutableStateFlow(savedStateHandle.get<String>("courseId") ?: "")
    val courseId: String get() = courseIdFlow.value

    private val _course = MutableStateFlow<Course?>(null)
    val course: StateFlow<Course?> = _course.asStateFlow()

    private val _courseSemester = MutableStateFlow<Semester?>(null)
    val courseSemester: StateFlow<Semester?> = _courseSemester.asStateFlow()

    val classes: StateFlow<List<ClassSession>> = combine(
        repository.activeClassesFlow,
        courseIdFlow
    ) { list, id -> list.filter { it.courseId == id } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allClasses: StateFlow<List<ClassSession>> = repository.activeClassesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val attendance: StateFlow<List<Attendance>> = courseIdFlow.flatMapLatest { id ->
        if (id.isBlank()) flowOf(emptyList()) else repository.getAttendanceForCourseFlow(id)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val attachments: StateFlow<List<com.anish18.classflow.core.data.model.CourseAttachment>> = courseIdFlow.flatMapLatest { id ->
        if (id.isBlank()) flowOf(emptyList()) else repository.getAttachmentsForCourseFlow(id)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val tasks: StateFlow<List<com.anish18.classflow.core.data.model.Task>> = combine(
        repository.allTasksFlow,
        courseIdFlow
    ) { list, id ->
        list.filter { it.courseId == id }
            .sortedWith(
                compareBy<com.anish18.classflow.core.data.model.Task> {
                    it.status.equals("completed", ignoreCase = true)
                }.thenBy { it.dueDate ?: "9999-99-99" }
            )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeSemester: StateFlow<Semester?> = repository.activeSemesterFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val holidays: StateFlow<List<com.anish18.classflow.core.data.model.Holiday>> = repository.allHolidaysFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val courseExams: StateFlow<List<Exam>> = combine(
        activeSemester,
        courseIdFlow
    ) { sem, id -> sem to id }.flatMapLatest { (sem, id) ->
        if (sem == null || id.isBlank()) flowOf(emptyList())
        else examRepository.getExamsForSemester(sem.id).map { list -> list.filter { it.courseId == id } }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val syllabusTopics: StateFlow<List<com.anish18.classflow.core.data.model.SyllabusTopic>> =
        courseIdFlow.flatMapLatest { id ->
            if (id.isBlank()) flowOf(emptyList())
            else repository.getSyllabusTopicsForCourseFlow(id)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch {
            courseIdFlow.collectLatest { id ->
                if (id.isBlank()) {
                    _course.value = null
                    _courseSemester.value = null
                } else {
                    val c = repository.getCourseById(id)
                    _course.value = c
                    _courseSemester.value = c?.let { repository.getSemesterById(it.semesterId) }
                }
            }
        }
    }

    fun setCourseId(id: String) {
        if (id.isNotBlank() && courseIdFlow.value != id) {
            _course.value = null
            _courseSemester.value = null
            courseIdFlow.value = id
        }
    }

    fun addClassSession(
        dayOfWeek: String,
        startTime: String,
        endTime: String,
        room: String?,
        repeatMode: String = "weekly",
        extraDate: String? = null,
        buildingBlock: String? = null,
        floor: String? = null
    ) {
        viewModelScope.launch {
            val semId = courseSemester.value?.id ?: activeSemester.value?.id ?: repository.getActiveSemester()?.id
            val isExtra = (repeatMode == "once")
            repository.insertClass(
                ClassSession(
                    id = UUID.randomUUID().toString(),
                    courseId = courseId,
                    dayOfWeek = dayOfWeek,
                    startTime = startTime,
                    endTime = endTime,
                    room = room,
                    semesterId = semId,
                    buildingBlock = buildingBlock,
                    floor = floor,
                    repeatMode = repeatMode,
                    isExtra = isExtra,
                    extraDate = extraDate
                )
            )
        }
    }

    fun deleteClassSession(classSession: ClassSession) {
        viewModelScope.launch {
            AlarmScheduler.cancelClassSessionAlarm(context, classSession.id)
            repository.deleteClass(classSession)
            undoManager.triggerUndo("Class session removed") {
                repository.insertClass(classSession)
            }
        }
    }

    fun addExam(title: String, type: String, examDate: String, examTime: String, location: String?, notes: String?) {
        viewModelScope.launch {
            val semId = courseSemester.value?.id ?: activeSemester.value?.id ?: return@launch
            val exam = Exam(
                title = title.trim(),
                examType = type,
                courseId = courseId,
                examDate = examDate,
                examTime = examTime,
                location = location?.trim()?.ifEmpty { null },
                notes = notes?.trim()?.ifEmpty { null },
                semesterId = semId
            )
            examRepository.addExam(exam)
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

    fun addTask(
        title: String,
        description: String?,
        dueDate: String?,
        dueTime: String?,
        priority: String = "medium"
    ) {
        viewModelScope.launch {
            val now = java.time.Instant.now().toString()
            val task = com.anish18.classflow.core.data.model.Task(
                id = UUID.randomUUID().toString(),
                courseId = courseId,
                title = title.trim(),
                description = description?.trim()?.ifEmpty { null },
                dueDate = dueDate?.ifEmpty { null },
                dueTime = dueTime?.ifEmpty { null },
                priority = priority,
                status = "pending",
                createdAt = now
            )
            repository.insertTask(task)
        }
    }

    fun updateTask(
        task: com.anish18.classflow.core.data.model.Task,
        title: String,
        description: String?,
        dueDate: String?,
        dueTime: String?,
        priority: String = task.priority
    ) {
        viewModelScope.launch {
            repository.updateTask(
                task.copy(
                    title = title.trim(),
                    description = description?.trim()?.ifEmpty { null },
                    dueDate = dueDate?.ifEmpty { null },
                    dueTime = dueTime?.ifEmpty { null },
                    priority = priority
                )
            )
        }
    }

    fun toggleTaskStatus(task: com.anish18.classflow.core.data.model.Task) {
        viewModelScope.launch {
            val isPending = task.status.equals("pending", ignoreCase = true)
            if (isPending) {
                AlarmScheduler.cancelTaskAlarm(context, task.id)
            }
            repository.updateTask(
                if (isPending) task.copy(status = "completed", completedAt = java.time.Instant.now().toString())
                else task.copy(status = "pending", completedAt = null)
            )
        }
    }

    fun deleteTask(task: com.anish18.classflow.core.data.model.Task) {
        viewModelScope.launch {
            AlarmScheduler.cancelTaskAlarm(context, task.id)
            repository.deleteTask(task)
            undoManager.triggerUndo("Task deleted") {
                repository.insertTask(task)
            }
        }
    }

    fun saveCourseNotes(notes: String) {
        viewModelScope.launch {
            val current = _course.value
            if (current != null) {
                val updated = current.copy(notes = notes)
                repository.updateCourse(updated)
                _course.value = updated
            }
        }
    }

    fun saveAttachmentUris(uris: String) {
        viewModelScope.launch {
            val current = _course.value
            if (current != null) {
                val updated = current.copy(attachmentUris = uris)
                repository.updateCourse(updated)
                _course.value = updated
            }
        }
    }

    fun saveMinAttendanceRequirement(requirement: Int) {
        viewModelScope.launch {
            val current = _course.value
            if (current != null) {
                val updated = current.copy(minAttendanceRequirement = requirement)
                repository.updateCourse(updated)
                _course.value = updated
            }
        }
    }

    fun deleteCourse() {
        viewModelScope.launch {
            val current = _course.value
            if (current != null) {
                examRepository.deleteExamsByCourse(current.id)
                repository.deleteCourse(current)
                undoManager.triggerUndo("Course deleted") {
                    repository.insertCourse(current)
                }
            }
        }
    }

    fun updateCourseDetails(
        name: String,
        shortName: String,
        professor: String,
        credits: Int,
        room: String,
        colorHex: String,
        professorEmail: String? = null,
        professorPhone: String? = null,
        syllabusUrl: String? = null,
        notes: String? = null
    ) {
        viewModelScope.launch {
            val current = _course.value
            if (current != null) {
                val updated = current.copy(
                    name = name.trim(),
                    shortName = shortName.trim(),
                    professor = professor.trim(),
                    credits = credits,
                    room = room.trim(),
                    color = colorHex,
                    professorEmail = professorEmail?.trim()?.ifEmpty { null },
                    professorPhone = professorPhone?.trim()?.ifEmpty { null },
                    syllabusUrl = syllabusUrl?.trim()?.ifEmpty { null },
                    notes = notes?.trim()?.ifEmpty { null }
                )
                repository.updateCourse(updated)
                _course.value = updated
            }
        }
    }

    fun updateCourseNotes(notes: String) {
        viewModelScope.launch {
            val current = _course.value ?: return@launch
            val updated = current.copy(notes = notes)
            repository.updateCourse(updated)
            _course.value = updated
        }
    }

    fun updateProfessorContacts(email: String, phone: String) {
        viewModelScope.launch {
            val current = _course.value ?: return@launch
            val updated = current.copy(
                professorEmail = email.trim().ifEmpty { null },
                professorPhone = phone.trim().ifEmpty { null }
            )
            repository.updateCourse(updated)
            _course.value = updated
        }
    }

    fun updateProfessorDetails(name: String, email: String, phone: String) {
        viewModelScope.launch {
            val current = _course.value ?: return@launch
            val updated = current.copy(
                professor = name.trim().ifEmpty { current.professor },
                professorEmail = email.trim().ifEmpty { null },
                professorPhone = phone.trim().ifEmpty { null }
            )
            repository.updateCourse(updated)
            _course.value = updated
        }
    }

    fun addAttachment(
        fileName: String,
        fileUri: android.net.Uri,
        context: Context,
        attachedDate: String? = null,
        classTime: String? = null
    ) {
        viewModelScope.launch {
            try {
                val attachmentsDir = java.io.File(context.filesDir, "attachments/$courseId").apply { mkdirs() }
                val destinationFile = java.io.File(attachmentsDir, "${System.currentTimeMillis()}_$fileName")
                context.contentResolver.openInputStream(fileUri)?.use { inputStream ->
                    destinationFile.outputStream().use { outputStream ->
                        inputStream.copyTo(outputStream)
                    }
                }

                val fileType = if (fileName.lowercase().endsWith(".pdf")) "pdf" else "image"

                val attachment = com.anish18.classflow.core.data.model.CourseAttachment(
                    id = UUID.randomUUID().toString(),
                    courseId = courseId,
                    fileName = fileName,
                    localPath = destinationFile.absolutePath,
                    fileType = fileType,
                    attachedDate = attachedDate,
                    attachedTime = classTime
                )
                repository.insertAttachment(attachment)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun deleteAttachment(attachment: com.anish18.classflow.core.data.model.CourseAttachment) {
        viewModelScope.launch {
            try {
                val file = java.io.File(attachment.localPath)
                if (file.exists()) {
                    file.delete()
                }
                repository.deleteAttachment(attachment)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun markAttendance(classId: String, date: String, status: String?, notes: String? = null) {
        viewModelScope.launch {
            try {
                val existing = repository.getAttendanceForClassAndDate(classId, date)
                
                if (status == null) {
                    if (existing != null) {
                        repository.deleteAttendance(existing)
                    }
                } else {
                    if (existing != null) {
                        repository.updateAttendance(existing.copy(status = status, notes = notes ?: existing.notes))
                    } else {
                        repository.insertAttendance(
                            Attendance(
                                id = UUID.randomUUID().toString(),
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
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun markAttendance(date: String, status: String?, notes: String? = null) {
        val localDate = try { java.time.LocalDate.parse(date) } catch (e: Exception) { null }
        val weekdayStr = localDate?.dayOfWeek?.name?.lowercase() ?: ""
        val session = classes.value.find { it.dayOfWeek.lowercase() == weekdayStr }
        val classId = session?.id ?: "unknown"
        markAttendance(classId, date, status, notes)
    }

    fun saveAttendanceNote(classId: String, date: String, note: String) {
        viewModelScope.launch {
            try {
                val existing = repository.getAttendanceForClassAndDate(classId, date)
                
                if (existing != null) {
                    repository.updateAttendance(existing.copy(notes = note.ifEmpty { null }))
                } else {
                    repository.insertAttendance(
                        Attendance(
                            id = UUID.randomUUID().toString(),
                            classId = classId,
                            courseId = courseId,
                            date = date,
                            status = com.anish18.classflow.core.data.model.AttendanceStatus.ABSENT.value,
                            notes = note.ifEmpty { null },
                            markedAt = java.time.Instant.now().toString()
                        )
                    )
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun saveAttendanceNote(date: String, note: String) {
        val localDate = try { java.time.LocalDate.parse(date) } catch (e: Exception) { null }
        val weekdayStr = localDate?.dayOfWeek?.name?.lowercase() ?: ""
        val session = classes.value.find { it.dayOfWeek.lowercase() == weekdayStr }
        val classId = session?.id ?: "unknown"
        saveAttendanceNote(classId, date, note)
    }

    fun shiftClassSession(
        classSession: ClassSession,
        originalDate: java.time.LocalDate,
        newDate: java.time.LocalDate,
        startTime: String,
        endTime: String,
        room: String
    ) {
        viewModelScope.launch {
            try {
                val allAttendance = repository.getAttendanceForCourse(classSession.courseId)
                val parentRecord = allAttendance.find { 
                    it.classId == classSession.id && it.shiftedToDate == originalDate.toString() && it.status == "shifted" 
                }
                
                if (parentRecord != null) {
                    if (newDate.toString() == parentRecord.date) {
                        repository.deleteAttendance(parentRecord)
                    } else {
                        val updatedParent = parentRecord.copy(
                            shiftedToDate = newDate.toString(),
                            shiftedStartTime = startTime,
                            shiftedEndTime = endTime,
                            shiftedRoom = room,
                            markedAt = System.currentTimeMillis().toString()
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
                        markedAt = System.currentTimeMillis().toString()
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
                        markedAt = System.currentTimeMillis().toString()
                    )
                    repository.insertAttendance(attendanceRecord)
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun updateClassSession(classSession: ClassSession) {
        viewModelScope.launch {
            repository.updateClass(classSession)
        }
    }

    fun saveSyllabus(syllabusJson: String) {
        viewModelScope.launch {
            val current = _course.value
            if (current != null) {
                val updated = current.copy(syllabusUrl = syllabusJson)
                repository.updateCourse(updated)
                _course.value = updated
            }
        }
    }

    fun addSyllabusTopic(
        unitTitle: String,
        topicTitle: String,
        linkedExamId: String?,
        estimatedMinutes: Int = 45
    ) {
        val cleanTopic = topicTitle.trim()
        if (cleanTopic.isEmpty() || courseId.isBlank()) return
        val cleanUnit = unitTitle.trim().ifBlank { "Unit 1" }
        viewModelScope.launch {
            val nextOrder = (syllabusTopics.value.maxOfOrNull { it.sortOrder } ?: -1) + 1
            repository.insertSyllabusTopic(
                com.anish18.classflow.core.data.model.SyllabusTopic(
                    courseId = courseId,
                    unitTitle = cleanUnit,
                    topicTitle = cleanTopic,
                    linkedExamId = linkedExamId,
                    estimatedMinutes = estimatedMinutes.coerceIn(15, 180),
                    sortOrder = nextOrder
                )
            )
        }
    }

    fun toggleSyllabusTopic(topic: com.anish18.classflow.core.data.model.SyllabusTopic) {
        viewModelScope.launch {
            repository.updateSyllabusTopic(topic.copy(isCompleted = !topic.isCompleted))
        }
    }

    fun linkSyllabusTopicToExam(
        topic: com.anish18.classflow.core.data.model.SyllabusTopic,
        examId: String?
    ) {
        viewModelScope.launch {
            repository.updateSyllabusTopic(topic.copy(linkedExamId = examId))
        }
    }

    fun deleteSyllabusTopic(topic: com.anish18.classflow.core.data.model.SyllabusTopic) {
        viewModelScope.launch {
            repository.deleteSyllabusTopic(topic)
        }
    }

    fun generateStudyPlan(targetExamId: String? = null) {
        val currentCourse = _course.value ?: return
        viewModelScope.launch {
            val allClasses = repository.activeClassesFlow.first()
            val attendance = repository.allAttendanceFlow.first()
            val tasksSnapshot = repository.allTasksFlow.first()
            val holidaysSnapshot = repository.allHolidaysFlow.first()
            val topics = repository.getSyllabusTopicsForCourse(currentCourse.id)

            val generated = com.anish18.classflow.core.data.util.RevisionPlanScheduler.planRevisionTasks(
                today = java.time.LocalDate.now(),
                nowTime = java.time.LocalTime.now(),
                course = currentCourse,
                topics = topics,
                courseExams = courseExams.value,
                allClasses = allClasses,
                allAttendance = attendance,
                existingTasks = tasksSnapshot,
                holidays = holidaysSnapshot,
                targetExamId = targetExamId
            )

            if (generated.isEmpty()) {
                val msg = if (topics.none { !it.isCompleted }) {
                    "Add uncompleted topics first to build a study plan"
                } else {
                    "Study plan is already up to date in your Tasks"
                }
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                return@launch
            }

            generated.forEach { repository.insertTask(it) }
            Toast.makeText(
                context,
                "Scheduled ${generated.size} revision block${if (generated.size == 1) "" else "s"} into free timetable gaps",
                Toast.LENGTH_LONG
            ).show()
        }
    }
}
