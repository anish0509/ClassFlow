package com.anish18.classflow.core.data.repository

import android.util.Log
import com.anish18.classflow.core.data.database.dao.*
import com.anish18.classflow.core.data.model.*
import com.anish18.classflow.core.data.util.AttachmentStorage
import com.anish18.classflow.core.data.util.TimeParser
import com.anish18.classflow.core.data.util.normalizeDay
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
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
import java.util.Locale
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
    // Single persistent scope for debounced widget updates — avoids spawning a new
    // CoroutineScope or flooding Glance updates on burst DB invalidations.
    private val widgetScope = CoroutineScope(ioDispatcher + SupervisorJob())
    private val widgetDebounceLock = Any()
    private var widgetUpdateJob: Job? = null

    init {
        database.invalidationTracker.addObserver(
            object : androidx.room.InvalidationTracker.Observer(
                arrayOf("semesters", "courses", "classes", "tasks", "attendance", "holidays")
            ) {
                override fun onInvalidated(tables: Set<String>) {
                    updateWidgetsDebounced()
                }
            }
        )
    }

    private fun updateWidgetsDebounced() {
        synchronized(widgetDebounceLock) {
            widgetUpdateJob?.cancel()
            widgetUpdateJob = widgetScope.launch {
                delay(150L)
                try {
                    com.anish18.classflow.core.widgets.ClassesWidget().updateAll(context)
                    com.anish18.classflow.core.widgets.TasksWidget().updateAll(context)
                } catch (e: Exception) {
                    Log.e("TimetableRepository", "Error updating Glance widgets", e)
                }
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
    
    suspend fun <T> runInTransaction(block: suspend () -> T): T = withContext(ioDispatcher) {
        database.withTransaction { block() }
    }

    suspend fun deleteSemester(semester: Semester) = withContext(ioDispatcher) {
        val semesterCourseIds = courseDao.getCoursesBySemester(semester.id).map { it.id }
        // Delete DB records first so failed transactions never orphan missing attachment files.
        semesterDao.deleteSemester(semester)
        semesterCourseIds.forEach { courseId ->
            AttachmentStorage.deleteCourseAttachmentsDir(context, courseId)
        }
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
        // Delete DB row first so attachment files remain intact if DB delete fails.
        courseDao.deleteCourse(course)
        val deleted = AttachmentStorage.deleteCourseAttachmentsDir(context, course.id)
        if (!deleted && !AttachmentStorage.isValidCourseId(course.id)) {
            Log.w("TimetableRepository", "Skipped attachment cleanup for invalid course ID")
        }
    }

    val allAttachmentsFlow: Flow<List<CourseAttachment>> =
        courseDao.getAllAttachmentsFlow()

    fun getAttachmentsForCourseFlow(courseId: String): Flow<List<CourseAttachment>> =
        courseDao.getAttachmentsForCourseFlow(courseId)

    suspend fun insertAttachment(attachment: CourseAttachment) = withContext(ioDispatcher) {
        courseDao.insertAttachment(attachment)
    }

    suspend fun deleteAttachment(attachment: CourseAttachment) = withContext(ioDispatcher) {
        courseDao.deleteAttachment(attachment)
        AttachmentStorage.deleteAttachmentFile(context, attachment.localPath)
    }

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

    suspend fun getAllAttendance(): List<Attendance> = withContext(ioDispatcher) {
        attendanceDao.getAllAttendance()
    }

    fun getAttendanceForCourseFlow(courseId: String): Flow<List<Attendance>> =
        attendanceDao.getAttendanceForCourseFlow(courseId)

    suspend fun getAttendanceForCourse(courseId: String): List<Attendance> =
        attendanceDao.getAttendanceForCourse(courseId)

    suspend fun getAttendanceForClassAndDate(classId: String, date: String): Attendance? =
        attendanceDao.getAttendanceForClassAndDate(classId, date)

    suspend fun getManualAttendanceForCourseAndDate(courseId: String, date: String): Attendance? =
        attendanceDao.getManualAttendanceForCourseAndDate(courseId, date)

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

    @Suppress("UNCHECKED_CAST")
    private fun <T> nonNullList(list: List<T>?): List<T> = list ?: emptyList()

    suspend fun restoreBackup(
        semesters: List<Semester>,
        courses: List<Course>,
        classes: List<ClassSession>,
        attendance: List<Attendance>,
        tasks: List<Task>,
        holidays: List<Holiday> = emptyList(),
        exams: List<Exam> = emptyList(),
        syllabusTopics: List<SyllabusTopic> = emptyList(),
        attachments: List<CourseAttachment> = emptyList()
    ) = withContext(ioDispatcher) {
        // Gson can inject runtime nulls into non-null Kotlin List parameters when JSON fields are missing.
        val rawSemesters = nonNullList(semesters as List<Semester>?)
        val rawCourses = nonNullList(courses as List<Course>?)
        val rawClasses = nonNullList(classes as List<ClassSession>?)
        val rawAttendance = nonNullList(attendance as List<Attendance>?)
        val rawTasks = nonNullList(tasks as List<Task>?)
        val rawHolidays = nonNullList(holidays as List<Holiday>?)
        val rawExams = nonNullList(exams as List<Exam>?)
        val rawSyllabusTopics = nonNullList(syllabusTopics as List<SyllabusTopic>?)
        val rawAttachments = nonNullList(attachments as List<CourseAttachment>?)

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

            // Enforce exactly one active semester on restore.
            val sanitizedSemesters = if (rawSemesters.isEmpty()) {
                emptyList()
            } else {
                val activeIndex = rawSemesters.indexOfFirst { it.isActive }.takeIf { it >= 0 } ?: 0
                rawSemesters.mapIndexed { idx, sem -> sem.copy(isActive = idx == activeIndex) }
            }

            val validSemesterIds = sanitizedSemesters.map { it.id }.toHashSet()
            val sanitizedCourses = rawCourses.filter { it.semesterId != null && validSemesterIds.contains(it.semesterId) }
            val validCourseIds = sanitizedCourses.map { it.id }.toHashSet()
            // Disallow semesterId == null classes so restored sessions are never invisible in active queries.
            val sanitizedClasses = rawClasses.filter {
                validCourseIds.contains(it.courseId) &&
                    it.semesterId != null &&
                    validSemesterIds.contains(it.semesterId)
            }
            val validClassIds = sanitizedClasses.map { it.id }.toHashSet()
            val sanitizedAttendance = rawAttendance
                .filter { validCourseIds.contains(it.courseId) }
                .map { att ->
                    val cid = att.classId?.takeIf { it.isNotBlank() && validClassIds.contains(it) }
                    if (cid == att.classId) att else att.copy(classId = cid)
                }
                .sortedByDescending { parseMarkedAtEpochMillis(it.markedAt) }
                .let { list ->
                    val seenClassDate = hashSetOf<Pair<String, String>>()
                    list.filter { att ->
                        val cid = att.classId ?: return@filter true
                        seenClassDate.add(cid to att.date.trim())
                    }
                }
            val sanitizedTasks = rawTasks.filter { it.courseId == null || validCourseIds.contains(it.courseId) }
            val seenHolidays = hashSetOf<Pair<String, String>>()
            val sanitizedHolidays = rawHolidays
                .map { it.copy(date = it.date.trim(), reason = it.reason.trim()) }
                .filter { seenHolidays.add(it.date to it.reason.lowercase(Locale.ROOT)) }
            val sanitizedExams = rawExams
                .filter { validSemesterIds.contains(it.semesterId) }
                .map { ex ->
                    val cid = ex.courseId?.takeIf { validCourseIds.contains(it) }
                    if (cid == ex.courseId) ex else ex.copy(courseId = cid)
                }

            val attachmentsRoot = AttachmentStorage.resolveRootDir(context)
            val sanitizedAttachments = rawAttachments.filter { att ->
                validCourseIds.contains(att.courseId) &&
                    AttachmentStorage.isPathWithinAttachmentsRoot(attachmentsRoot, att.localPath)
            }

            sanitizedSemesters.forEach { semesterDao.insertSemester(it) }
            sanitizedCourses.forEach { courseDao.insertCourse(it) }
            sanitizedClasses.forEach { classSessionDao.insertClass(it) }
            sanitizedAttendance.forEach { attendanceDao.insertAttendance(it) }
            sanitizedTasks.forEach { taskDao.insertTask(it) }
            sanitizedHolidays.forEach { holidayDao.insertHoliday(it) }

            // Capture actual inserted Exam IDs and remap syllabusTopic.linkedExamId accurately.
            val usedExamIds = hashSetOf<Long>()
            val examIdMap = hashMapOf<String, String>()
            sanitizedExams.forEach { ex ->
                val insertCandidate = if (ex.id > 0L && usedExamIds.add(ex.id)) ex else ex.copy(id = 0L)
                val insertedId = examDao.insertExam(insertCandidate)
                usedExamIds.add(insertedId)
                if (ex.id > 0L) {
                    examIdMap.putIfAbsent(ex.id.toString(), insertedId.toString())
                }
            }

            rawSyllabusTopics
                .filter { validCourseIds.contains(it.courseId) }
                .map { topic ->
                    val remapped = topic.linkedExamId?.let { examIdMap[it] }
                    if (remapped == topic.linkedExamId) topic else topic.copy(linkedExamId = remapped)
                }
                .forEach { syllabusTopicDao.insertTopic(it) }

            sanitizedAttachments.forEach { courseDao.insertAttachment(it) }
        }
    }

    suspend fun importSharedSemester(
        semester: Semester,
        courses: List<Course>,
        classes: List<ClassSession>
    ): Semester = withContext(ioDispatcher) {
        database.withTransaction {
            val existingSemesters = semesterDao.getAllSemesters()
            val existingSemesterIds = existingSemesters.map { it.id }.toHashSet()
            val existingNames = existingSemesters.map { it.name.lowercase(Locale.ROOT).trim() }

            var finalName = semester.name.trim()
            if (existingNames.contains(finalName.lowercase(Locale.ROOT))) {
                var suffix = 1
                var candidate = "$finalName (Imported)"
                while (existingNames.contains(candidate.lowercase(Locale.ROOT))) {
                    suffix++
                    candidate = "$finalName (Imported $suffix)"
                }
                finalName = candidate
            }

            // Remap colliding primary keys so REPLACE never overwrites existing user semesters/courses/classes.
            val finalSemesterId = if (semester.id.isBlank() || existingSemesterIds.contains(semester.id)) {
                UUID.randomUUID().toString()
            } else {
                semester.id
            }

            val existingCourseIds = courseDao.getAllCoursesIdsSnapshot()
            val existingClassIds = classSessionDao.getAllClassIdsSnapshot()

            val courseIdMap = hashMapOf<String, String>()
            val validCourses = courses
                .filter { it.semesterId == null || it.semesterId == semester.id }
                .map { course ->
                    val mappedId = if (course.id.isBlank() || existingCourseIds.contains(course.id) || courseIdMap.containsValue(course.id)) {
                        UUID.randomUUID().toString()
                    } else {
                        course.id
                    }
                    courseIdMap[course.id] = mappedId
                    course.copy(id = mappedId, semesterId = finalSemesterId)
                }

            val usedClassIds = existingClassIds.toHashSet()
            val validClasses = classes
                .filter { courseIdMap.containsKey(it.courseId) && (it.semesterId == null || it.semesterId == semester.id) }
                .map { session ->
                    val mappedClassId = if (session.id.isBlank() || !usedClassIds.add(session.id)) {
                        UUID.randomUUID().toString().also { usedClassIds.add(it) }
                    } else {
                        session.id
                    }
                    session.copy(
                        id = mappedClassId,
                        courseId = courseIdMap.getValue(session.courseId),
                        semesterId = finalSemesterId
                    )
                }

            // Deactivate existing semesters so the imported semester becomes immediately visible
            semesterDao.deactivateAllSemesters()

            val finalSemester = semester.copy(id = finalSemesterId, name = finalName, isActive = true)
            semesterDao.insertSemester(finalSemester)
            validCourses.forEach { courseDao.insertCourse(it) }
            validClasses.forEach { classSessionDao.insertClass(it) }
            finalSemester
        }
    }

    private suspend fun CourseDao.getAllCoursesIdsSnapshot(): Set<String> =
        database.openHelper.readableDatabase.query("SELECT id FROM courses").use { cursor ->
            buildSet {
                while (cursor.moveToNext()) add(cursor.getString(0))
            }
        }

    private suspend fun ClassSessionDao.getAllClassIdsSnapshot(): Set<String> =
        database.openHelper.readableDatabase.query("SELECT id FROM classes").use { cursor ->
            buildSet {
                while (cursor.moveToNext()) add(cursor.getString(0))
            }
        }

    private fun parseMinutesOrNull(timeStr: String): Int? = TimeParser.parseMinutesOrNull(timeStr)

    private fun sessionsDatesCanOverlap(
        candidate: ClassSession,
        existing: ClassSession,
        referenceDate: LocalDate = LocalDate.now()
    ): Boolean {
        val candMode = candidate.repeatMode.lowercase(Locale.ROOT)
        val existMode = existing.repeatMode.lowercase(Locale.ROOT)
        val candOnce = candMode == "once" || candidate.isExtra
        val existOnce = existMode == "once" || existing.isExtra
        val candAnchor = candidate.extraDate?.trim()?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        val existAnchor = existing.extraDate?.trim()?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

        if (candOnce && existOnce) {
            return candAnchor != null && candAnchor == existAnchor
        }
        if (candOnce && candAnchor != null) {
            return existing.isActiveOnDate(candAnchor)
        }
        if (existOnce && existAnchor != null) {
            return candidate.isActiveOnDate(existAnchor)
        }
        if (candMode == "weekly" && existMode == "weekly") {
            return candidate.dayOfWeek.normalizeDay().equals(existing.dayOfWeek.normalizeDay(), ignoreCase = true)
        }
        if (candMode == "yearly" && candAnchor != null) {
            for (y in 0..7) {
                val year = maxOf(referenceDate.year, candAnchor.year) + y
                val probe = LocalDate.of(year, candAnchor.month, candAnchor.dayOfMonth.coerceAtMost(candAnchor.withYear(year).lengthOfMonth()))
                if (candidate.isActiveOnDate(probe) && existing.isActiveOnDate(probe)) return true
            }
            return false
        }
        if (existMode == "yearly" && existAnchor != null) {
            for (y in 0..7) {
                val year = maxOf(referenceDate.year, existAnchor.year) + y
                val probe = LocalDate.of(year, existAnchor.month, existAnchor.dayOfMonth.coerceAtMost(existAnchor.withYear(year).lengthOfMonth()))
                if (candidate.isActiveOnDate(probe) && existing.isActiveOnDate(probe)) return true
            }
            return false
        }

        // Covers weekly vs bi-weekly/monthly, bi-weekly vs bi-weekly, monthly vs monthly, etc.
        val start = listOfNotNull(referenceDate, candAnchor, existAnchor).maxOrNull() ?: referenceDate
        for (offset in 0..366) {
            val date = start.plusDays(offset.toLong())
            if (candidate.isActiveOnDate(date) && existing.isActiveOnDate(date)) return true
        }
        return false
    }

    suspend fun checkClash(
        dayOfWeek: String,
        startTime: String,
        endTime: String,
        semesterId: String?,
        excludeClassId: String? = null,
        repeatMode: String = "weekly",
        extraDate: String? = null
    ): ClassSession? {
        val effectiveSemesterId = semesterId ?: getActiveSemester()?.id ?: return null
        val classesInSemester = getClassesBySemester(effectiveSemesterId)
        val start1 = parseMinutesOrNull(startTime) ?: return null
        val end1 = parseMinutesOrNull(endTime) ?: return null
        if (end1 <= start1) return null

        val candidate = ClassSession(
            id = excludeClassId ?: "__candidate__",
            courseId = "__candidate__",
            dayOfWeek = dayOfWeek.normalizeDay(),
            startTime = startTime,
            endTime = endTime,
            room = null,
            semesterId = effectiveSemesterId,
            isExtra = repeatMode.equals("once", ignoreCase = true),
            extraDate = extraDate,
            repeatMode = repeatMode
        )

        for (session in classesInSemester) {
            if (session.id == excludeClassId) continue
            if (!sessionsDatesCanOverlap(candidate, session)) continue

            val start2 = parseMinutesOrNull(session.startTime) ?: continue
            val end2 = parseMinutesOrNull(session.endTime) ?: continue
            if (start1 < end2 && start2 < end1) {
                return session
            }
        }
        return null
    }

    // Holidays (academic holidays MUST NOT delete existing attendance or shifted rows)
    val allHolidaysFlow: Flow<List<Holiday>> = holidayDao.getAllHolidaysFlow()

    suspend fun getAllHolidays(): List<Holiday> = withContext(ioDispatcher) {
        holidayDao.getAllHolidays()
    }

    suspend fun addHoliday(date: String, reason: String, isAcademic: Boolean = true): Holiday = withContext(ioDispatcher) {
        database.withTransaction {
            val cleanDate = date.trim()
            val cleanReason = reason.trim()
            val existing = holidayDao.getHolidaysByDate(cleanDate)
                .firstOrNull { it.reason.trim().equals(cleanReason, ignoreCase = true) }
            if (existing != null) {
                val updated = existing.copy(reason = cleanReason, isAcademic = isAcademic)
                holidayDao.insertHoliday(updated)
                updated
            } else {
                val holiday = Holiday(id = UUID.randomUUID().toString(), date = cleanDate, reason = cleanReason, isAcademic = isAcademic)
                holidayDao.insertHoliday(holiday)
                holiday
            }
        }
    }

    suspend fun insertHoliday(holiday: Holiday) = withContext(ioDispatcher) {
        database.withTransaction {
            val cleanDate = holiday.date.trim()
            val cleanReason = holiday.reason.trim()
            val existing = holidayDao.getHolidaysByDate(cleanDate)
                .firstOrNull { it.reason.trim().equals(cleanReason, ignoreCase = true) && it.id != holiday.id }
            val normalized = if (existing != null) {
                holiday.copy(id = existing.id, date = cleanDate, reason = cleanReason)
            } else {
                holiday.copy(date = cleanDate, reason = cleanReason)
            }
            holidayDao.insertHoliday(normalized)
        }
    }

    suspend fun updateHoliday(holiday: Holiday) = insertHoliday(holiday)

    suspend fun addHolidays(holidays: List<Holiday>) = withContext(ioDispatcher) {
        database.withTransaction {
            val seen = hashSetOf<Pair<String, String>>()
            val deduped = holidays
                .map { it.copy(date = it.date.trim(), reason = it.reason.trim()) }
                .filter { seen.add(it.date to it.reason.lowercase(Locale.ROOT)) }
            holidayDao.insertHolidays(deduped)
        }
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
