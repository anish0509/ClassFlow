package com.anish18.classflow.features.coursedetails

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.anish18.classflow.core.alarm.AlarmScheduler
import com.anish18.classflow.core.data.model.Attendance
import com.anish18.classflow.core.data.model.ClassSession
import com.anish18.classflow.core.data.model.Course
import com.anish18.classflow.core.data.model.CourseAttachment
import com.anish18.classflow.core.data.model.Exam
import com.anish18.classflow.core.data.model.Semester
import com.anish18.classflow.core.data.model.SyllabusTopic
import com.anish18.classflow.core.data.model.Task
import com.anish18.classflow.core.data.repository.ExamRepository
import com.anish18.classflow.core.data.repository.TimetableRepository
import com.anish18.classflow.core.designsystem.components.GlobalUndoManager
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import java.util.UUID
import javax.inject.Inject

private const val MAX_ATTACHMENT_BYTES = 25L * 1024L * 1024L

private fun sanitizeAttachmentName(raw: String?): String {
    val base = raw.orEmpty()
        .substringAfterLast('/')
        .substringAfterLast('\\')
        .replace("..", "")
        .replace(Regex("""[^A-Za-z0-9._\- ]"""), "_")
        .trim()
        .trim('.')
    return if (base.isEmpty()) "attachment" else base.take(120)
}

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

    private val _isCourseLoaded = MutableStateFlow(false)
    val isCourseLoaded: StateFlow<Boolean> = _isCourseLoaded.asStateFlow()

    val course: StateFlow<Course?> = combine(
        repository.allCoursesFlow.onEach { _isCourseLoaded.value = true },
        courseIdFlow
    ) { allCourses, id ->
        if (id.isBlank()) null else allCourses.firstOrNull { it.id == id }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val courseSemester: StateFlow<Semester?> = combine(
        course,
        repository.allSemestersFlow
    ) { c, semesters ->
        c?.semesterId?.let { sid -> semesters.firstOrNull { it.id == sid } }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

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
        courseSemester,
        activeSemester,
        courseIdFlow
    ) { cs, active, id -> (cs ?: active) to id }.flatMapLatest { (sem, id) ->
        if (sem == null || id.isBlank()) flowOf(emptyList())
        else examRepository.getExamsForSemester(sem.id).map { list -> list.filter { it.courseId == id } }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val syllabusTopics: StateFlow<List<SyllabusTopic>> =
        courseIdFlow.flatMapLatest { id ->
            if (id.isBlank()) flowOf(emptyList())
            else repository.getSyllabusTopicsForCourseFlow(id)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun setCourseId(id: String) {
        if (id.isNotBlank() && courseIdFlow.value != id) {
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
            val currentCourse = course.value ?: repository.getCourseById(courseId)
            val semId = currentCourse?.semesterId ?: repository.getActiveSemester()?.id ?: run {
                _toastMessage.emit("Please create or select an active semester first.")
                return@launch
            }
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

    fun addExam(
        title: String,
        type: String,
        examDate: String,
        examTime: String,
        location: String?,
        notes: String?,
        reminderMinutesBefore: Int = 60
    ) {
        viewModelScope.launch {
            val currentCourse = course.value ?: repository.getCourseById(courseId)
            val semId = currentCourse?.semesterId ?: repository.getActiveSemester()?.id ?: run {
                _toastMessage.emit("Please create or select an active semester first.")
                return@launch
            }
            val exam = Exam(
                title = title.trim(),
                examType = type,
                courseId = courseId,
                examDate = examDate,
                examTime = examTime,
                location = location?.trim()?.ifEmpty { null },
                notes = notes?.trim()?.ifEmpty { null },
                semesterId = semId,
                reminderMinutesBefore = reminderMinutesBefore.coerceAtLeast(5)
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

    fun saveMinAttendanceRequirement(requirement: Int) {
        viewModelScope.launch {
            val current = repository.getCourseById(courseId) ?: return@launch
            repository.updateCourse(current.copy(minAttendanceRequirement = requirement.coerceIn(50, 100)))
        }
    }

    fun deleteCourse() {
        viewModelScope.launch {
            val current = repository.getCourseById(courseId) ?: return@launch
            val prevClasses = repository.allClassesFlow.first().filter { it.courseId == current.id }
            val prevClassIds = prevClasses.map { it.id }.toHashSet()
            val prevAttendance = repository.allAttendanceFlow.first().filter {
                it.courseId == current.id || (it.classId != null && it.classId in prevClassIds)
            }
            val prevTasks = repository.getTasksForCourse(current.id)
            val prevExams = current.semesterId?.let { examRepository.getExamsBySemester(it) }.orEmpty()
                .filter { it.courseId == current.id }
            val prevTopics = repository.getSyllabusTopicsForCourse(current.id)
            val prevAttachments = repository.getAttachmentsForCourseFlow(current.id).first()

            val undoBackupDir = withContext(Dispatchers.IO) {
                val srcDir = File(context.filesDir, "attachments/${current.id}")
                val dstDir = File(context.cacheDir, "undo_attachments/${current.id}")
                runCatching {
                    if (dstDir.exists()) dstDir.deleteRecursively()
                    if (srcDir.exists()) {
                        dstDir.mkdirs()
                        srcDir.copyRecursively(dstDir, overwrite = true)
                    }
                }
                dstDir
            }

            prevClasses.forEach { AlarmScheduler.cancelClassSessionAlarm(context, it.id) }
            prevTasks.forEach { AlarmScheduler.cancelTaskAlarm(context, it.id) }
            prevExams.forEach { AlarmScheduler.cancelExamAlarm(context, it.id) }

            examRepository.deleteExamsByCourse(current.id)
            repository.deleteCourse(current)
            undoManager.triggerUndo("Course deleted") {
                withContext(Dispatchers.IO) {
                    runCatching {
                        if (undoBackupDir.exists()) {
                            val targetDir = File(context.filesDir, "attachments/${current.id}").apply { mkdirs() }
                            undoBackupDir.copyRecursively(targetDir, overwrite = true)
                            undoBackupDir.deleteRecursively()
                        }
                    }
                }
                repository.insertCourse(current)
                prevClasses.forEach { repository.insertClass(it) }
                prevAttendance.forEach { repository.insertAttendance(it) }
                prevTasks.forEach { repository.insertTask(it) }
                prevExams.forEach { examRepository.addExam(it) }
                prevTopics.forEach { repository.insertSyllabusTopic(it) }
                prevAttachments.forEach { repository.insertAttachment(it) }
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
            val current = repository.getCourseById(courseId) ?: return@launch
            val legacySyllabus = current.syllabusUrl?.takeIf { it.trim().startsWith("[{") }
            val legacyNotes = current.notes?.takeIf { it.trim().startsWith("[{") }
            val updated = current.copy(
                name = name.trim(),
                shortName = shortName.trim(),
                professor = professor.trim(),
                credits = credits.coerceIn(1, 30),
                room = room.trim(),
                color = colorHex,
                professorEmail = professorEmail?.trim()?.ifEmpty { null },
                professorPhone = professorPhone?.trim()?.ifEmpty { null },
                syllabusUrl = syllabusUrl?.trim()?.ifEmpty { legacySyllabus } ?: legacySyllabus,
                notes = notes?.trim()?.ifEmpty { legacyNotes } ?: legacyNotes
            )
            repository.updateCourse(updated)
        }
    }

    fun addAttachment(
        fileUri: Uri,
        context: Context,
        attachedDate: String? = null,
        classTime: String? = null
    ) {
        val currentCourseId = courseId
        if (currentCourseId.isBlank()) return
        viewModelScope.launch {
            var destinationFile: File? = null
            try {
                val attachment = withContext(Dispatchers.IO) {
                    val resolver = context.contentResolver
                    var rawName: String? = null
                    resolver.query(fileUri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                        val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (nameIndex != -1 && cursor.moveToFirst()) {
                            rawName = cursor.getString(nameIndex)
                        }
                    }
                    val safeName = sanitizeAttachmentName(rawName)
                    val attachmentsRoot = File(context.filesDir, "attachments").apply { mkdirs() }
                    val attachmentsDir = File(attachmentsRoot, currentCourseId).apply { mkdirs() }
                    if (!attachmentsDir.canonicalFile.toPath().startsWith(attachmentsRoot.canonicalFile.toPath())) {
                        throw SecurityException("Invalid attachment course directory")
                    }
                    val dest = File(attachmentsDir, "${System.currentTimeMillis()}_$safeName")
                    if (!dest.canonicalFile.toPath().startsWith(attachmentsDir.canonicalFile.toPath())) {
                        throw SecurityException("Invalid attachment file path")
                    }
                    destinationFile = dest

                    val inputStream = resolver.openInputStream(fileUri)
                        ?: throw IllegalStateException("Could not open selected file")
                    inputStream.use { input ->
                        dest.outputStream().use { output ->
                            val buffer = ByteArray(8192)
                            var total = 0L
                            while (true) {
                                val read = input.read(buffer)
                                if (read <= 0) break
                                total += read
                                if (total > MAX_ATTACHMENT_BYTES) {
                                    throw IllegalArgumentException("File exceeds 25 MB limit")
                                }
                                output.write(buffer, 0, read)
                            }
                        }
                    }

                    val mimeType = resolver.getType(fileUri)?.lowercase(Locale.US)
                    val fileType = when {
                        mimeType == "application/pdf" || safeName.lowercase(Locale.US).endsWith(".pdf") -> "pdf"
                        mimeType?.startsWith("image/") == true -> "image"
                        else -> "other"
                    }

                    CourseAttachment(
                        id = UUID.randomUUID().toString(),
                        courseId = currentCourseId,
                        fileName = safeName,
                        localPath = dest.absolutePath,
                        fileType = fileType,
                        attachedDate = attachedDate,
                        attachedTime = classTime
                    )
                }
                repository.insertAttachment(attachment)
            } catch (e: CancellationException) {
                destinationFile?.let { runCatching { it.delete() } }
                throw e
            } catch (e: IllegalArgumentException) {
                destinationFile?.let { runCatching { it.delete() } }
                _toastMessage.emit("Attachment exceeds the 25 MB limit.")
            } catch (e: Exception) {
                destinationFile?.let { runCatching { it.delete() } }
                Log.e("CourseDetailsVM", "Failed to save attachment", e)
                _toastMessage.emit("Could not attach selected file.")
            }
        }
    }

    fun deleteAttachment(attachment: CourseAttachment) {
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val root = File(context.filesDir, "attachments").canonicalFile.toPath()
                    val file = File(attachment.localPath).canonicalFile
                    if (file.toPath().startsWith(root) && file.exists()) {
                        file.delete()
                    }
                }
                repository.deleteAttachment(attachment)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("CourseDetailsVM", "Failed to delete attachment", e)
                _toastMessage.emit("Could not delete attachment.")
            }
        }
    }

    fun updateClassSession(classSession: ClassSession) {
        viewModelScope.launch {
            repository.updateClass(classSession)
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
            val nextOrder = (repository.getSyllabusTopicsForCourse(courseId).maxOfOrNull { it.sortOrder } ?: -1) + 1
            repository.insertSyllabusTopic(
                SyllabusTopic(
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

    fun toggleSyllabusTopic(topic: SyllabusTopic) {
        viewModelScope.launch {
            repository.updateSyllabusTopic(topic.copy(isCompleted = !topic.isCompleted))
        }
    }

    fun linkSyllabusTopicToExam(
        topic: SyllabusTopic,
        examId: String?
    ) {
        viewModelScope.launch {
            repository.updateSyllabusTopic(topic.copy(linkedExamId = examId))
        }
    }

    fun deleteSyllabusTopic(topic: SyllabusTopic) {
        viewModelScope.launch {
            repository.deleteSyllabusTopic(topic)
        }
    }

    fun generateStudyPlan(targetExamId: String? = null) {
        viewModelScope.launch {
            val currentCourse = course.value ?: repository.getCourseById(courseId) ?: return@launch
            val allClasses = repository.activeClassesFlow.first()
            val attendanceSnapshot = repository.allAttendanceFlow.first()
            val tasksSnapshot = repository.allTasksFlow.first()
            val holidaysSnapshot = repository.allHolidaysFlow.first()
            val topics = repository.getSyllabusTopicsForCourse(currentCourse.id)
            val examsSnapshot = courseExams.first()

            val generated = com.anish18.classflow.core.data.util.RevisionPlanScheduler.planRevisionTasks(
                today = java.time.LocalDate.now(),
                nowTime = java.time.LocalTime.now(),
                course = currentCourse,
                topics = topics,
                courseExams = examsSnapshot,
                allClasses = allClasses,
                allAttendance = attendanceSnapshot,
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
                _toastMessage.emit(msg)
                return@launch
            }

            generated.forEach { repository.insertTask(it) }
            _toastMessage.emit(
                "Scheduled ${generated.size} revision block${if (generated.size == 1) "" else "s"} into free timetable gaps"
            )
        }
    }
}
