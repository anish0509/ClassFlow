package com.anish18.classflow.features.tasks

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.anish18.classflow.core.alarm.AlarmScheduler
import com.anish18.classflow.core.data.model.Course
import com.anish18.classflow.core.data.model.Exam
import com.anish18.classflow.core.data.model.Semester
import com.anish18.classflow.core.data.model.Task
import com.anish18.classflow.core.data.repository.ExamRepository
import com.anish18.classflow.core.data.repository.TimetableRepository
import com.anish18.classflow.core.designsystem.components.GlobalUndoManager
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class TasksViewModel @Inject constructor(
    private val repository: TimetableRepository,
    private val examRepository: ExamRepository,
    private val undoManager: GlobalUndoManager,
    @ApplicationContext private val context: Context
) : ViewModel() {

    val currentSemester: StateFlow<Semester?> = repository.activeSemesterFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val courses: StateFlow<List<Course>> = repository.activeCoursesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val tasks: StateFlow<List<Task>> = repository.allTasksFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val exams: StateFlow<List<Exam>> = currentSemester.flatMapLatest { sem ->
        if (sem == null) flowOf(emptyList())
        else examRepository.getExamsForSemester(sem.id)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _selectedFilterType = MutableStateFlow("All") // "All", "Tasks", "Exams"
    val selectedFilterType: StateFlow<String> = _selectedFilterType.asStateFlow()

    private val _selectedCourseId = MutableStateFlow<String?>(null) // null = all courses
    val selectedCourseId: StateFlow<String?> = _selectedCourseId.asStateFlow()

    fun setFilterType(type: String) {
        _selectedFilterType.value = type
    }

    fun setSelectedCourseId(courseId: String?) {
        _selectedCourseId.value = courseId
    }

    // Pomodoro / Focus Timer state
    private val _timerDuration = MutableStateFlow(25 * 60)
    val timerDuration = _timerDuration.asStateFlow()

    private val _secondsRemaining = MutableStateFlow(25 * 60)
    val secondsRemaining = _secondsRemaining.asStateFlow()

    private val _isTimerRunning = MutableStateFlow(false)
    val isTimerRunning = _isTimerRunning.asStateFlow()

    private var timerJob: Job? = null

    fun startTimer() {
        if (_isTimerRunning.value) return
        _isTimerRunning.value = true
        timerJob = viewModelScope.launch {
            while (_secondsRemaining.value > 0 && _isTimerRunning.value) {
                delay(1000)
                _secondsRemaining.value -= 1
            }
            if (_secondsRemaining.value == 0) {
                _isTimerRunning.value = false
            }
        }
    }

    fun pauseTimer() {
        _isTimerRunning.value = false
        timerJob?.cancel()
    }

    fun resetTimer(durationMinutes: Int = 25) {
        pauseTimer()
        _timerDuration.value = durationMinutes * 60
        _secondsRemaining.value = durationMinutes * 60
    }

    // -------------------------------------------------------------------------
    // Tasks CRUD
    // -------------------------------------------------------------------------
    fun addTask(
        title: String,
        description: String?,
        courseId: String?,
        dueDate: String?,
        dueTime: String?,
        priority: String
    ) {
        viewModelScope.launch {
            val newTask = Task(
                id = UUID.randomUUID().toString(),
                courseId = courseId,
                title = title.trim(),
                description = description?.trim()?.ifEmpty { null },
                dueDate = dueDate?.ifEmpty { null },
                dueTime = dueTime?.ifEmpty { null },
                priority = priority,
                status = "pending",
                createdAt = Instant.now().toString()
            )
            repository.insertTask(newTask)
        }
    }

    fun toggleTaskStatus(task: Task) {
        viewModelScope.launch {
            val updatedTask = if (task.status == "pending") {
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

    fun updateTask(task: Task, title: String, courseId: String?, dueDate: String?, dueTime: String?) {
        viewModelScope.launch {
            val updatedTask = task.copy(
                title = title.trim(),
                courseId = courseId,
                dueDate = dueDate?.ifEmpty { null },
                dueTime = dueTime?.ifEmpty { null }
            )
            repository.updateTask(updatedTask)
        }
    }

    // -------------------------------------------------------------------------
    // Exams CRUD
    // -------------------------------------------------------------------------
    fun addExam(
        title: String,
        examType: String,
        courseId: String?,
        examDate: String,
        examTime: String,
        location: String?,
        notes: String?,
        reminderMinutes: Int = 60
    ) {
        val sem = currentSemester.value ?: return
        viewModelScope.launch {
            val exam = Exam(
                title = title.trim(),
                examType = examType,
                courseId = courseId,
                examDate = examDate,
                examTime = examTime,
                location = location?.trim()?.ifEmpty { null },
                notes = notes?.trim()?.ifEmpty { null },
                semesterId = sem.id,
                reminderMinutesBefore = reminderMinutes
            )
            examRepository.addExam(exam)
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
