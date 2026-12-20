package com.anish18.classflow

import com.anish18.classflow.core.data.model.Attendance
import com.anish18.classflow.core.data.model.ClassSession
import com.anish18.classflow.core.data.model.Course
import com.anish18.classflow.core.data.model.Exam
import com.anish18.classflow.core.data.model.Holiday
import com.anish18.classflow.core.data.model.SyllabusTopic
import com.anish18.classflow.core.data.model.Task
import com.anish18.classflow.core.data.util.RevisionPlanScheduler
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class RevisionPlanSchedulerTest {

    @Test
    fun `schedules incomplete syllabus topics into free timetable gaps avoiding lectures and holidays`() {
        val today = LocalDate.of(2026, 12, 7) // Monday
        val course = Course(
            id = "c-algo",
            name = "Design of Algorithms",
            shortName = "CS-212",
            professor = "Prof. Sood",
            room = "A13",
            color = "#00BCD4",
            semesterId = "sem1"
        )
        // Monday 08:00-11:00 busy, Tuesday holiday, Wednesday 08:00-10:00 busy
        val sessions = listOf(
            ClassSession(
                id = "s-mon",
                courseId = "c-algo",
                dayOfWeek = "Monday",
                startTime = "08:00",
                endTime = "11:00",
                room = "A13",
                semesterId = "sem1"
            ),
            ClassSession(
                id = "s-wed",
                courseId = "c-algo",
                dayOfWeek = "Wednesday",
                startTime = "08:00",
                endTime = "10:00",
                room = "A13",
                semesterId = "sem1"
            )
        )
        val holidays = listOf(
            Holiday(id = "h1", date = "2026-12-08", reason = "Campus Holiday", isAcademic = true)
        )
        val exam = Exam(
            id = 7L,
            title = "Final Exam",
            examType = "Final",
            courseId = "c-algo",
            examDate = "2026-12-10",
            semesterId = "sem1"
        )
        val topics = listOf(
            SyllabusTopic(id = "t1", courseId = "c-algo", unitTitle = "Unit 1", topicTitle = "Already Done", isCompleted = true, sortOrder = 0),
            SyllabusTopic(id = "t2", courseId = "c-algo", unitTitle = "Unit 2", topicTitle = "Dynamic Programming", isCompleted = false, linkedExamId = "7", estimatedMinutes = 45, sortOrder = 1),
            SyllabusTopic(id = "t3", courseId = "c-algo", unitTitle = "Unit 3", topicTitle = "Network Flow", isCompleted = false, linkedExamId = "7", estimatedMinutes = 45, sortOrder = 2)
        )

        val tasks = RevisionPlanScheduler.planRevisionTasks(
            today = today,
            nowTime = LocalTime.of(7, 0),
            course = course,
            topics = topics,
            courseExams = listOf(exam),
            allClasses = sessions,
            allAttendance = emptyList<Attendance>(),
            existingTasks = emptyList(),
            holidays = holidays,
            targetExamId = "7"
        )

        assertEquals(2, tasks.size)
        assertTrue(tasks.none { it.title.contains("Already Done") })
        assertTrue(tasks.none { it.dueDate == "2026-12-08" }) // Tuesday academic holiday skipped
        val mondayTask = tasks.firstOrNull { it.dueDate == "2026-12-07" }
        if (mondayTask != null) {
            // Monday 08:00-11:00 is occupied so first open slot starts at 11:00
            assertFalse(mondayTask.dueTime == "08:00" || mondayTask.dueTime == "09:00" || mondayTask.dueTime == "10:00")
            assertEquals("11:00", mondayTask.dueTime)
        }
    }

    @Test
    fun `counts untimed pending tasks toward daily cap before scheduling new revision tasks`() {
        val today = LocalDate.of(2026, 12, 7) // Monday
        val course = Course(
            id = "c-algo",
            name = "Design of Algorithms",
            shortName = "CS-212",
            professor = "Prof. Sood",
            room = "A13",
            color = "#00BCD4",
            semesterId = "sem1"
        )
        val exam = Exam(
            id = 8L,
            title = "Quiz",
            examType = "Quiz",
            courseId = "c-algo",
            examDate = "2026-12-10",
            semesterId = "sem1"
        )
        val topics = listOf(
            SyllabusTopic(id = "t10", courseId = "c-algo", unitTitle = "U1", topicTitle = "Greedy Algorithms", isCompleted = false, linkedExamId = "8", estimatedMinutes = 45, sortOrder = 0)
        )
        val existingUntimedOnMonday = listOf(
            Task("e1", "c-algo", "Read notes", null, "2026-12-07", null, createdAt = "2026-12-06T10:00:00Z"),
            Task("e2", "c-algo", "Finish sheet", null, "2026-12-07", null, createdAt = "2026-12-06T10:00:00Z")
        )

        val tasks = RevisionPlanScheduler.planRevisionTasks(
            today = today,
            nowTime = LocalTime.of(7, 0),
            course = course,
            topics = topics,
            courseExams = listOf(exam),
            allClasses = emptyList(),
            allAttendance = emptyList(),
            existingTasks = existingUntimedOnMonday,
            holidays = emptyList(),
            targetExamId = "8"
        )

        assertEquals(1, tasks.size)
        // Monday already has 2 untimed tasks, so scheduler spills cleanly to Tuesday 2026-12-08
        assertEquals("2026-12-08", tasks.first().dueDate)
    }
}
