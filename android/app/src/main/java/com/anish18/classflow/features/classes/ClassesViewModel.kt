package com.anish18.classflow.features.classes

import android.content.Context
import android.widget.Toast
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.anish18.classflow.core.alarm.AlarmScheduler
import com.anish18.classflow.core.data.model.ClassSession
import com.anish18.classflow.core.data.model.Course
import com.anish18.classflow.core.data.model.Semester
import com.anish18.classflow.core.data.repository.AppSettings
import com.anish18.classflow.core.data.repository.TimetableRepository
import com.anish18.classflow.core.designsystem.components.GlobalUndoManager
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

@HiltViewModel
class ClassesViewModel @Inject constructor(
    private val repository: TimetableRepository,
    private val examRepository: com.anish18.classflow.core.data.repository.ExamRepository,
    private val appSettings: AppSettings,
    private val undoManager: GlobalUndoManager,
    @ApplicationContext private val context: Context
) : ViewModel() {

    private val _toastMessage = MutableSharedFlow<String>()
    val toastMessage = _toastMessage.asSharedFlow()

    val activeSemester: StateFlow<Semester?> = repository.activeSemesterFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val semesters: StateFlow<List<Semester>> = repository.allSemestersFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val courses: StateFlow<List<Course>> = repository.activeCoursesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val classes: StateFlow<List<ClassSession>> = repository.activeClassesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val attendance: StateFlow<List<com.anish18.classflow.core.data.model.Attendance>> = repository.allAttendanceFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val holidays: StateFlow<List<com.anish18.classflow.core.data.model.Holiday>> = repository.allHolidaysFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** Recently used room/venue strings, persisted across sessions (max 5). */
    val recentRooms: StateFlow<List<String>> = appSettings.recentRooms
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun addCourse(name: String, shortName: String, professor: String, credits: Int, room: String, color: String) {
        viewModelScope.launch {
            val semesterId = repository.getActiveSemester()?.id ?: return@launch
            val newCourse = Course(
                id = UUID.randomUUID().toString(),
                name = name,
                shortName = shortName,
                professor = professor,
                credits = credits,
                room = room,
                color = color,
                semesterId = semesterId
            )
            repository.insertCourse(newCourse)
        }
    }

    fun updateCourse(course: Course) {
        viewModelScope.launch {
            repository.updateCourse(course)
        }
    }

    fun deleteCourse(course: Course) {
        viewModelScope.launch {
            examRepository.deleteExamsByCourse(course.id)
            repository.deleteCourse(course)
            undoManager.triggerUndo("Course deleted") {
                repository.insertCourse(course)
            }
        }
    }

    fun addClassSession(
        courseId: String,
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
            val semesterId = repository.getActiveSemester()?.id ?: return@launch
            val isExtra = (repeatMode == "once")
            val newSession = ClassSession(
                id = UUID.randomUUID().toString(),
                courseId = courseId,
                dayOfWeek = dayOfWeek,
                startTime = startTime,
                endTime = endTime,
                room = room,
                semesterId = semesterId,
                buildingBlock = buildingBlock,
                floor = floor,
                repeatMode = repeatMode,
                isExtra = isExtra,
                extraDate = extraDate
            )
            repository.insertClass(newSession)
            // Persist the room to recent rooms
            if (!room.isNullOrBlank()) {
                appSettings.addRecentRoom(room)
            }
        }
    }

    fun addCourseAndClassSession(
        courseName: String,
        courseShortName: String,
        professor: String,
        colorHex: String,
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
            val semesterId = repository.getActiveSemester()?.id ?: return@launch
            val courseId = UUID.randomUUID().toString()
            val newCourse = Course(
                id = courseId,
                name = courseName.trim(),
                shortName = courseShortName.trim(),
                professor = professor.trim(),
                credits = 3,
                room = room?.trim() ?: "",
                color = colorHex,
                semesterId = semesterId
            )
            repository.insertCourse(newCourse)
            val newSession = ClassSession(
                id = UUID.randomUUID().toString(),
                courseId = courseId,
                dayOfWeek = dayOfWeek,
                startTime = startTime,
                endTime = endTime,
                room = room,
                semesterId = semesterId,
                buildingBlock = buildingBlock,
                floor = floor,
                repeatMode = repeatMode,
                isExtra = (repeatMode == "once"),
                extraDate = extraDate
            )
            repository.insertClass(newSession)
            if (!room.isNullOrBlank()) {
                appSettings.addRecentRoom(room)
            }
        }
    }

    fun deleteClassSession(session: ClassSession) {
        viewModelScope.launch {
            AlarmScheduler.cancelClassSessionAlarm(context, session.id)
            repository.deleteClass(session)
            undoManager.triggerUndo("Class deleted") {
                repository.insertClass(session)
            }
        }
    }
}
