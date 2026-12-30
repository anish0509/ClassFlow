package com.anish18.classflow.features.schedule

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import com.anish18.classflow.core.alarm.AlarmScheduler
import com.anish18.classflow.core.data.model.Attendance
import com.anish18.classflow.core.data.model.ClassSession
import com.anish18.classflow.core.data.model.Course
import com.anish18.classflow.core.data.model.Exam
import com.anish18.classflow.core.data.model.Holiday
import com.anish18.classflow.core.data.model.Semester
import com.anish18.classflow.core.data.model.Task
import com.anish18.classflow.core.data.repository.AppSettings
import com.anish18.classflow.core.data.repository.ExamRepository
import com.anish18.classflow.core.data.repository.TimetableRepository
import com.anish18.classflow.core.designsystem.components.GlobalUndoManager
import java.time.Instant
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class ScheduleViewModel @Inject constructor(
    private val repository: TimetableRepository,
    private val examRepository: ExamRepository,
    private val appSettings: AppSettings,
    private val undoManager: GlobalUndoManager,
    @ApplicationContext private val context: Context
) : ViewModel() {

    val activeSemester: StateFlow<Semester?> = repository.activeSemesterFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val courses: StateFlow<List<Course>> = repository.activeCoursesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val classes: StateFlow<List<ClassSession>> = repository.activeClassesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val attendance: StateFlow<List<Attendance>> = repository.allAttendanceFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val tasks: StateFlow<List<Task>> = combine(
        repository.allTasksFlow,
        courses,
        activeSemester
    ) { allTasks, activeCourses, sem ->
        if (sem == null) return@combine emptyList()
        val courseIds = activeCourses.map { it.id }.toHashSet()
        allTasks.filter { it.courseId == null || it.courseId in courseIds }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val exams: StateFlow<List<Exam>> = activeSemester.flatMapLatest { sem ->
        if (sem == null) flowOf(emptyList()) else examRepository.getExamsForSemester(sem.id)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val holidays: StateFlow<List<Holiday>> = repository.allHolidaysFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val showTasksOnTimetable: StateFlow<Boolean> = appSettings.showTasksOnTimetable

    fun toggleTaskStatus(task: Task) {
        viewModelScope.launch {
            val updated = if (task.status.equals("completed", ignoreCase = true)) {
                task.copy(status = "pending", completedAt = null)
            } else {
                AlarmScheduler.cancelTaskAlarm(context, task.id)
                task.copy(status = "completed", completedAt = Instant.now().toString())
            }
            repository.updateTask(updated)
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

    fun deleteTask(task: Task) {
        viewModelScope.launch {
            AlarmScheduler.cancelTaskAlarm(context, task.id)
            repository.deleteTask(task)
            undoManager.triggerUndo("Task deleted") {
                repository.insertTask(task)
            }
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

    fun markAttendance(classSession: ClassSession, date: String, status: String) {
        viewModelScope.launch {
            val existing = repository.getAttendanceForClassAndDate(classSession.id, date)
            if (existing != null) {
                if (existing.status.equals(status, ignoreCase = true)) {
                    repository.deleteAttendance(existing)
                } else {
                    repository.updateAttendance(existing.copy(status = status))
                }
            } else {
                repository.insertAttendance(
                    Attendance(
                        id = UUID.randomUUID().toString(),
                        courseId = classSession.courseId,
                        classId = classSession.id,
                        date = date,
                        status = status,
                        markedAt = Instant.now().toString()
                    )
                )
            }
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
                    repository.insertAttendance(
                        parentRecord.copy(
                            shiftedToDate = newDate.toString(),
                            shiftedStartTime = startTime,
                            shiftedEndTime = endTime,
                            shiftedRoom = room,
                            markedAt = java.time.Instant.now().toString()
                        )
                    )
                }
                val originalDateRecord = allAttendance.find {
                    it.classId == classSession.id && it.date == originalDate.toString() && it.status != "shifted"
                }
                if (originalDateRecord != null) {
                    repository.deleteAttendance(originalDateRecord)
                }
            } else {
                val existing = repository.getAttendanceForClassAndDate(classSession.id, originalDate.toString())
                val record = existing?.copy(
                    status = "shifted",
                    shiftedToDate = newDate.toString(),
                    shiftedStartTime = startTime,
                    shiftedEndTime = endTime,
                    shiftedRoom = room,
                    markedAt = java.time.Instant.now().toString()
                ) ?: Attendance(
                    id = UUID.randomUUID().toString(),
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
                repository.insertAttendance(record)
            }
        }
    }

    fun restoreShiftClassSession(classSession: ClassSession, targetDate: LocalDate) {
        viewModelScope.launch {
            val dateStr = targetDate.toString()
            val allAttendance = repository.getAttendanceForCourse(classSession.courseId)

            val shiftedToRecords = allAttendance.filter {
                it.classId == classSession.id && it.shiftedToDate == dateStr && it.status == "shifted"
            }
            shiftedToRecords.forEach { repository.deleteAttendance(it) }

            val shiftedFromRecords = allAttendance.filter {
                it.classId == classSession.id && it.date == dateStr && it.status == "shifted"
            }
            shiftedFromRecords.forEach { repository.deleteAttendance(it) }
        }
    }

    fun addHoliday(date: String, reason: String, isAcademic: Boolean = true) {
        viewModelScope.launch {
            repository.addHoliday(date, reason, isAcademic)
        }
    }

    fun updateHoliday(holiday: Holiday) {
        viewModelScope.launch {
            repository.insertHoliday(holiday)
        }
    }

    fun removeHoliday(holiday: Holiday) {
        viewModelScope.launch {
            repository.removeHoliday(holiday)
        }
    }

    fun deleteClassSession(classSession: ClassSession) {
        viewModelScope.launch {
            repository.deleteClass(classSession)
        }
    }
}
