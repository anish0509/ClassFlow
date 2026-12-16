package com.anish18.classflow.core.data.repository

import com.anish18.classflow.core.data.database.dao.*
import com.anish18.classflow.core.data.model.*
import com.anish18.classflow.core.data.util.normalizeDay
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import androidx.glance.appwidget.updateAll
import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.withContext
import com.anish18.classflow.core.data.database.TimetableDatabase
import androidx.room.withTransaction
import com.anish18.classflow.core.data.di.IoDispatcher
import kotlinx.coroutines.CoroutineDispatcher
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TimetableRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val database: TimetableDatabase,
    private val semesterDao: SemesterDao,
    private val courseDao: CourseDao,
    private val classSessionDao: ClassSessionDao,
    private val attendanceDao: AttendanceDao,
    private val taskDao: TaskDao,
    private val holidayDao: HolidayDao,
    private val examDao: ExamDao,
    private val syllabusTopicDao: SyllabusTopicDao,
    private val appSettings: AppSettings,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher
) {
    // Single persistent scope for widget updates — avoids spawning a new
    // CoroutineScope on every DB invalidation event.
    private val widgetScope = CoroutineScope(ioDispatcher + SupervisorJob())

    init {
        database.invalidationTracker.addObserver(
            object : androidx.room.InvalidationTracker.Observer(
                arrayOf("semesters", "courses", "classes", "tasks", "attendance", "holidays", "exams", "syllabus_topics")
            ) {
                override fun onInvalidated(tables: Set<String>) {
                    updateWidgets()
                }
            }
        )
    }

    private fun updateWidgets() {
        widgetScope.launch {
            try {
                com.anish18.classflow.core.widgets.ClassesWidget().updateAll(context)
                com.anish18.classflow.core.widgets.TasksWidget().updateAll(context)
            } catch (e: Exception) {
                android.util.Log.e("TimetableRepository", "Error updating Glance widgets", e)
            }
        }
    }



    // Semesters
    val allSemestersFlow: Flow<List<Semester>> = semesterDao.getAllSemestersFlow()
    val activeSemesterFlow: Flow<Semester?> = semesterDao.getActiveSemesterFlow()

    // All Courses & Classes
    val allCoursesFlow: Flow<List<Course>> = courseDao.getAllCoursesFlow()
    val allClassesFlow: Flow<List<ClassSession>> = classSessionDao.getAllClassesFlow()

    suspend fun getActiveSemester(): Semester? = semesterDao.getActiveSemester()
    
    suspend fun insertSemester(semester: Semester) = withContext(ioDispatcher) {
        semesterDao.insertSemester(semester)
    }
    
    suspend fun updateSemester(semester: Semester) = withContext(ioDispatcher) {
        semesterDao.updateSemester(semester)
    }
    
    suspend fun deleteSemester(semester: Semester) = withContext(ioDispatcher) {
        semesterDao.deleteSemester(semester)
    }
    
    suspend fun setActiveSemester(semesterId: String) = withContext(ioDispatcher) {
        semesterDao.setActiveSemester(semesterId)
    }

    suspend fun getSemesterById(id: String?): Semester? = withContext(ioDispatcher) {
        if (id == null) null else semesterDao.getSemesterById(id)
    }

    // Courses (dynamically filtered by active semester)
    @OptIn(ExperimentalCoroutinesApi::class)
    val activeCoursesFlow: Flow<List<Course>> = activeSemesterFlow.flatMapLatest { semester ->
        if (semester != null) {
            courseDao.getCoursesBySemesterFlow(semester.id)
        } else {
            flowOf(emptyList())
        }
    }

    fun getCoursesBySemesterFlow(semesterId: String): Flow<List<Course>> =
        courseDao.getCoursesBySemesterFlow(semesterId)

    suspend fun getCoursesBySemester(semesterId: String): List<Course> =
        courseDao.getCoursesBySemester(semesterId)

    suspend fun getCourseById(id: String): Course? = courseDao.getCourseById(id)
    
    suspend fun insertCourse(course: Course) = withContext(ioDispatcher) {
        courseDao.insertCourse(course)
    }
    
    suspend fun updateCourse(course: Course) = withContext(ioDispatcher) {
        courseDao.updateCourse(course)
    }
    
    suspend fun deleteCourse(course: Course) = withContext(ioDispatcher) {
        try {
            val attachmentsDir = java.io.File(context.filesDir, "attachments/${course.id}")
            if (attachmentsDir.exists()) {
                attachmentsDir.deleteRecursively()
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        courseDao.deleteCourse(course)
    }

    val allAttachmentsFlow: Flow<List<com.anish18.classflow.core.data.model.CourseAttachment>> =
        courseDao.getAllAttachmentsFlow()

    fun getAttachmentsForCourseFlow(courseId: String): Flow<List<com.anish18.classflow.core.data.model.CourseAttachment>> =
        courseDao.getAttachmentsForCourseFlow(courseId)

    suspend fun insertAttachment(attachment: com.anish18.classflow.core.data.model.CourseAttachment) =
        courseDao.insertAttachment(attachment)

    suspend fun deleteAttachment(attachment: com.anish18.classflow.core.data.model.CourseAttachment) =
        courseDao.deleteAttachment(attachment)

    // Classes (dynamically filtered by active semester)
    @OptIn(ExperimentalCoroutinesApi::class)
    val activeClassesFlow: Flow<List<ClassSession>> = activeSemesterFlow.flatMapLatest { semester ->
        if (semester != null) {
            classSessionDao.getClassesBySemesterFlow(semester.id)
        } else {
            flowOf(emptyList())
        }
    }

    suspend fun getClassesBySemester(semesterId: String): List<ClassSession> =
        classSessionDao.getClassesBySemester(semesterId)

    suspend fun getClassById(id: String): ClassSession? = classSessionDao.getClassById(id)

    fun getClassesForDayFlow(semesterId: String, day: String): Flow<List<ClassSession>> =
        classSessionDao.getClassesForDayFlow(semesterId, day)

    suspend fun insertClass(classSession: ClassSession) = withContext(ioDispatcher) {
        classSessionDao.insertClass(classSession)
    }
    
    suspend fun updateClass(classSession: ClassSession) = withContext(ioDispatcher) {
        classSessionDao.updateClass(classSession)
    }
    
    suspend fun deleteClass(classSession: ClassSession) = withContext(ioDispatcher) {
        classSessionDao.deleteClass(classSession)
    }

    // Attendance
    val allAttendanceFlow: Flow<List<Attendance>> = attendanceDao.getAllAttendanceFlow()

    fun getAttendanceForCourseFlow(courseId: String): Flow<List<Attendance>> =
        attendanceDao.getAttendanceForCourseFlow(courseId)

    suspend fun getAttendanceForCourse(courseId: String): List<Attendance> =
        attendanceDao.getAttendanceForCourse(courseId)

    suspend fun getAttendanceForClassAndDate(classId: String, date: String): Attendance? =
        attendanceDao.getAttendanceForClassAndDate(classId, date)

    suspend fun insertAttendance(attendance: Attendance) = attendanceDao.insertAttendance(attendance)
    // Preferred for mark-attendance flows: semantically correct update-or-insert.
    suspend fun upsertAttendance(attendance: Attendance) = attendanceDao.upsertAttendance(attendance)
    suspend fun updateAttendance(attendance: Attendance) = attendanceDao.updateAttendance(attendance)
    suspend fun deleteAttendance(attendance: Attendance) = attendanceDao.deleteAttendance(attendance)

    // Tasks
    val allTasksFlow: Flow<List<Task>> = taskDao.getAllTasksFlow()

    fun getTasksForCourseFlow(courseId: String): Flow<List<Task>> =
        taskDao.getTasksForCourseFlow(courseId)

    suspend fun getTaskById(id: String): Task? = taskDao.getTaskById(id)
    suspend fun insertTask(task: Task) = taskDao.insertTask(task)
    suspend fun updateTask(task: Task) = taskDao.updateTask(task)
    suspend fun deleteTask(task: Task) = taskDao.deleteTask(task)
    /** Returns all pending (non-completed) tasks — used by Flow AI. */
    suspend fun getPendingTasks(): List<Task> = withContext(ioDispatcher) { taskDao.getPendingTasks() }
    /** Returns tasks for a specific course — used by Flow AI. */
    suspend fun getTasksForCourse(courseId: String): List<Task> = withContext(ioDispatcher) { taskDao.getTasksForCourse(courseId) }

    suspend fun clearAllData() = withContext(ioDispatcher) {
        database.clearAllTables()
    }

    suspend fun seedDemoData() = withContext(ioDispatcher) {
        // Clear all tables first
        database.clearAllTables()
        
        val semesterId = UUID.randomUUID().toString()
        val today = LocalDate.now()
        val semester = Semester(
            id = semesterId,
            name = "Semester 4",
            startDate = today.toString(),
            endDate = today.plusMonths(4).toString(),
            isActive = true
        )
        insertSemester(semester)
        
        val course1Id = UUID.randomUUID().toString()
        val course1 = Course(
            id = course1Id,
            name = "Mobile Application Development",
            shortName = "MAD",
            professor = "Dr. Smith",
            credits = 4,
            room = "Lab 3",
            color = "#FF00E5",
            semesterId = semesterId
        )
        insertCourse(course1)

        val course2Id = UUID.randomUUID().toString()
        val course2 = Course(
            id = course2Id,
            name = "Artificial Intelligence",
            shortName = "AI",
            professor = "Dr. Jones",
            credits = 3,
            room = "Room 101",
            color = "#00E5FF",
            semesterId = semesterId
        )
        insertCourse(course2)

        val course3Id = UUID.randomUUID().toString()
        val course3 = Course(
            id = course3Id,
            name = "Design & Analysis of Algorithms",
            shortName = "DAA",
            professor = "Dr. Dave",
            credits = 4,
            room = "Room 204",
            color = "#00FF66",
            semesterId = semesterId
        )
        insertCourse(course3)

        val days = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday")
        days.forEach { day ->
            if (day == "Monday" || day == "Wednesday") {
                insertClass(ClassSession(
                    id = UUID.randomUUID().toString(),
                    courseId = course1Id,
                    dayOfWeek = day,
                    startTime = "09:00",
                    endTime = "10:30",
                    room = "Lab 3",
                    semesterId = semesterId
                ))
            }
            if (day == "Tuesday" || day == "Thursday") {
                insertClass(ClassSession(
                    id = UUID.randomUUID().toString(),
                    courseId = course2Id,
                    dayOfWeek = day,
                    startTime = "11:00",
                    endTime = "12:30",
                    room = "Room 101",
                    semesterId = semesterId
                ))
            }
            if (day == "Wednesday" || day == "Friday") {
                insertClass(ClassSession(
                    id = UUID.randomUUID().toString(),
                    courseId = course3Id,
                    dayOfWeek = day,
                    startTime = "14:00",
                    endTime = "15:30",
                    room = "Room 204",
                    semesterId = semesterId
                ))
            }
        }

        insertTask(Task(
            id = UUID.randomUUID().toString(),
            courseId = course1Id,
            title = "MAD App Overhaul Project",
            description = "Complete rewrite of the app in Kotlin and Compose",
            priority = "high",
            status = "pending",
            dueDate = today.plusDays(7).toString(),
            createdAt = System.currentTimeMillis().toString()
        ))

        insertTask(Task(
            id = UUID.randomUUID().toString(),
            courseId = course2Id,
            title = "AI Neural Networks Quiz",
            description = "Prepare chapters 3 and 4 on backpropagation",
            priority = "medium",
            status = "pending",
            dueDate = today.plusDays(3).toString(),
            createdAt = System.currentTimeMillis().toString()
        ))

        insertTask(Task(
            id = UUID.randomUUID().toString(),
            courseId = course3Id,
            title = "Algorithms Assignment 2",
            description = "Solve dynamic programming and greedy algorithm problems",
            priority = "low",
            status = "completed",
            dueDate = today.minusDays(1).toString(),
            createdAt = System.currentTimeMillis().toString()
        ))
    }

    suspend fun restoreBackup(
        semesters: List<Semester>,
        courses: List<Course>,
        classes: List<ClassSession>,
        attendance: List<Attendance>,
        tasks: List<Task>,
        holidays: List<Holiday> = emptyList(),
        exams: List<Exam> = emptyList(),
        syllabusTopics: List<SyllabusTopic> = emptyList()
    ) = withContext(ioDispatcher) {
        database.withTransaction {
            val db = database.openHelper.writableDatabase
            db.execSQL("DELETE FROM syllabus_topics")
            db.execSQL("DELETE FROM exams")
            db.execSQL("DELETE FROM course_attachments")
            db.execSQL("DELETE FROM holidays")
            db.execSQL("DELETE FROM tasks")
            db.execSQL("DELETE FROM attendance")
            db.execSQL("DELETE FROM classes")
            db.execSQL("DELETE FROM courses")
            db.execSQL("DELETE FROM semesters")

            val validCourseIds = courses.map { it.id }.toHashSet()
            semesters.forEach { semesterDao.insertSemester(it) }
            courses.forEach { courseDao.insertCourse(it) }
            classes.forEach { classSessionDao.insertClass(it) }
            attendance.forEach { attendanceDao.insertAttendance(it) }
            tasks.forEach { taskDao.insertTask(it) }
            holidays.forEach { holidayDao.insertHoliday(it) }
            exams.forEach { examDao.insertExam(it) }
            syllabusTopics
                .filter { validCourseIds.contains(it.courseId) }
                .forEach { syllabusTopicDao.insertTopic(it) }
        }
    }

    suspend fun importSharedSemester(
        semester: Semester,
        courses: List<Course>,
        classes: List<ClassSession>
    ): Semester = withContext(ioDispatcher) {
        database.withTransaction {
            val existingSemesters = semesterDao.getAllSemesters()
            val existingNames = existingSemesters.map { it.name.lowercase().trim() }

            var finalName = semester.name.trim()
            if (existingNames.contains(finalName.lowercase())) {
                var suffix = 1
                var candidate = "$finalName (Imported)"
                while (existingNames.contains(candidate.lowercase())) {
                    suffix++
                    candidate = "$finalName (Imported $suffix)"
                }
                finalName = candidate
            }

            // Deactivate existing semesters so the imported semester becomes immediately visible
            semesterDao.deactivateAllSemesters()

            val finalSemester = semester.copy(name = finalName, isActive = true)
            semesterDao.insertSemester(finalSemester)
            courses.forEach { courseDao.insertCourse(it) }
            classes.forEach { classSessionDao.insertClass(it) }
            finalSemester
        }
    }

    private fun timeToMinutes(timeStr: String): Int {
        return try {
            val parts = timeStr.split(":")
            val hours = parts[0].toInt()
            val minutes = parts[1].toInt()
            hours * 60 + minutes
        } catch (e: Exception) {
            0
        }
    }

    suspend fun checkClash(dayOfWeek: String, startTime: String, endTime: String, semesterId: String?, excludeClassId: String? = null): ClassSession? {
        if (semesterId == null) return null

        val targetDayNormalized = dayOfWeek.normalizeDay()
        val classesInSemester = getClassesBySemester(semesterId)
        val start1 = timeToMinutes(startTime)
        val end1 = timeToMinutes(endTime)
        for (session in classesInSemester) {
            if (session.id == excludeClassId) continue
            if (session.dayOfWeek.normalizeDay().equals(targetDayNormalized, ignoreCase = true)) {
                val start2 = timeToMinutes(session.startTime)
                val end2 = timeToMinutes(session.endTime)
                if (start1 < end2 && start2 < end1) {
                    return session
                }
            }
        }
        return null
    }

    // Holidays
    val allHolidaysFlow: Flow<List<Holiday>> = holidayDao.getAllHolidaysFlow()

    suspend fun addHoliday(date: String, reason: String, isAcademic: Boolean = true): Holiday = withContext(ioDispatcher) {
        if (isAcademic) {
            attendanceDao.deleteAttendanceForDate(date)
        }
        val holiday = Holiday(id = java.util.UUID.randomUUID().toString(), date = date, reason = reason, isAcademic = isAcademic)
        holidayDao.insertHoliday(holiday)
        holiday
    }

    suspend fun insertHoliday(holiday: Holiday) = withContext(ioDispatcher) {
        if (holiday.isAcademic) {
            attendanceDao.deleteAttendanceForDate(holiday.date)
        }
        holidayDao.insertHoliday(holiday)
    }

    suspend fun updateHoliday(holiday: Holiday) = insertHoliday(holiday)

    suspend fun addHolidays(holidays: List<Holiday>) = withContext(ioDispatcher) {
        holidays.filter { it.isAcademic }.forEach { attendanceDao.deleteAttendanceForDate(it.date) }
        holidayDao.insertHolidays(holidays)
    }

    suspend fun removeHoliday(holiday: Holiday) = withContext(ioDispatcher) {
        holidayDao.deleteHoliday(holiday)
    }

    suspend fun removeHolidayByDate(date: String) = withContext(ioDispatcher) {
        holidayDao.deleteHolidaysByDate(date)
    }

    // Syllabus Topics
    val allSyllabusTopicsFlow: Flow<List<SyllabusTopic>> = syllabusTopicDao.getAllSyllabusTopicsFlow()

    fun getSyllabusTopicsForCourseFlow(courseId: String): Flow<List<SyllabusTopic>> =
        syllabusTopicDao.getTopicsForCourseFlow(courseId)

    suspend fun getAllSyllabusTopics(): List<SyllabusTopic> = withContext(ioDispatcher) {
        syllabusTopicDao.getAllSyllabusTopics()
    }

    suspend fun getSyllabusTopicsForCourse(courseId: String): List<SyllabusTopic> = withContext(ioDispatcher) {
        syllabusTopicDao.getTopicsForCourse(courseId)
    }

    suspend fun insertSyllabusTopic(topic: SyllabusTopic) = withContext(ioDispatcher) {
        syllabusTopicDao.insertTopic(topic)
    }

    suspend fun insertSyllabusTopics(topics: List<SyllabusTopic>) = withContext(ioDispatcher) {
        syllabusTopicDao.insertTopics(topics)
    }

    suspend fun updateSyllabusTopic(topic: SyllabusTopic) = withContext(ioDispatcher) {
        syllabusTopicDao.updateTopic(topic)
    }

    suspend fun deleteSyllabusTopic(topic: SyllabusTopic) = withContext(ioDispatcher) {
        syllabusTopicDao.deleteTopic(topic)
    }
}
