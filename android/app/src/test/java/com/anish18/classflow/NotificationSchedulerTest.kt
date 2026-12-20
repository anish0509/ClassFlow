package com.anish18.classflow

import com.anish18.classflow.core.alarm.AlarmScheduler
import com.anish18.classflow.core.alarm.LiveClassNotificationUpdater
import com.anish18.classflow.core.data.model.Attendance
import com.anish18.classflow.core.data.model.ClassSession
import com.anish18.classflow.core.data.model.Course
import com.anish18.classflow.core.data.model.Exam
import com.anish18.classflow.core.data.model.Holiday
import com.anish18.classflow.core.data.model.Semester
import com.anish18.classflow.core.data.model.Task
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

class NotificationSchedulerTest {

    private val activeSemester = Semester(
        id = "sem-5",
        name = "Autumn 2026",
        startDate = "2026-08-01",
        endDate = "2026-12-15",
        isActive = true
    )

    private val course = Course(
        id = "c1",
        name = "Artificial Intelligence",
        shortName = "CS-305",
        professor = "Dr. Dutt",
        room = "A13-1A",
        color = "#0A84FF",
        semesterId = "sem-5"
    )

    private val mondaySession = ClassSession(
        id = "s-mon",
        courseId = "c1",
        dayOfWeek = "Monday",
        startTime = "09:00",
        endTime = "09:50",
        room = "A13-1A",
        semesterId = "sem-5",
        repeatMode = "weekly"
    )

    @Test
    fun `stops class, study-mode, digest, exam, and course-task notifications after semester endDate`() {
        // Dec 17, 2026 is AFTER activeSemester.endDate (Dec 15, 2026)
        val afterEnd = LocalDateTime.of(2026, 12, 17, 7, 0)

        val classPlan = AlarmScheduler.computeNextClassTrigger(
            session = mondaySession,
            course = course,
            activeSemester = activeSemester,
            attendances = emptyList(),
            holidays = emptyList(),
            bufferMinutes = 10,
            now = afterEnd
        )
        assertNull("Class reminder must not schedule after semester endDate", classPlan)

        val (activeNow, studyTriggers) = AlarmScheduler.computeStudyModeBlockTriggers(
            classes = listOf(mondaySession),
            activeSemester = activeSemester,
            holidays = emptyList(),
            dndBufferMinutes = 5,
            now = LocalDateTime.of(2026, 12, 21, 9, 10) // Monday 9:10 after semester ended
        )
        assertFalse(activeNow)
        assertTrue("Study mode DND triggers must be empty after semester endDate", studyTriggers.isEmpty())

        val digestPlan = AlarmScheduler.computeNextDigestTrigger(
            enabled = true,
            targetTime = LocalTime.of(7, 30),
            activeSemester = activeSemester,
            now = afterEnd
        )
        assertNull("Daily digest must not schedule after semester endDate", digestPlan)

        val examFuture = Exam(
            id = 42L,
            title = "Makeup Quiz",
            examType = "Quiz",
            courseId = "c1",
            examDate = "2026-12-20",
            examTime = "10:00",
            semesterId = "sem-5",
            reminderMinutesBefore = 30
        )
        val examPlans = AlarmScheduler.computeExamReminderTriggers(
            exams = listOf(examFuture),
            courses = listOf(course),
            activeSemester = activeSemester,
            enabled = true,
            now = afterEnd
        )
        assertTrue("Active semester ended; ended-semester exams must not fire", examPlans.isEmpty())

        val courseTask = Task(
            id = "t1",
            courseId = "c1",
            title = "Submit AI Project",
            description = null,
            dueDate = "2026-12-19",
            dueTime = "17:00",
            priority = "high",
            status = "pending",
            createdAt = "0"
        )
        val standaloneTask = Task(
            id = "t2",
            courseId = null,
            title = "Book flight home",
            description = null,
            dueDate = "2026-12-20",
            dueTime = null,
            priority = "medium",
            status = "pending",
            createdAt = "0"
        )
        val taskPlans = AlarmScheduler.computeTaskReminderTriggers(
            tasks = listOf(courseTask, standaloneTask),
            courses = listOf(course),
            activeSemester = activeSemester,
            enabled = true,
            bufferMinutes = 30,
            now = afterEnd
        )
        assertEquals(1, taskPlans.size)
        assertEquals("t2", taskPlans.first().taskId)
        // Untimed tasks default to 09:00 minus 30m buffer = 08:30 (not 23:29!)
        assertEquals(LocalDateTime.of(2026, 12, 20, 8, 30), taskPlans.first().fireDateTime)
    }

    @Test
    fun `clamps pre-semester reminders forward to startDate and skips holidays and cancelled slots`() {
        val beforeStart = LocalDateTime.of(2026, 7, 25, 8, 0)
        val planBeforeStart = AlarmScheduler.computeNextClassTrigger(
            session = mondaySession,
            course = course,
            activeSemester = activeSemester,
            attendances = emptyList(),
            holidays = emptyList(),
            bufferMinutes = 10,
            now = beforeStart
        )
        assertNotNull(planBeforeStart)
        // Aug 1, 2026 is Saturday; first Monday inside semester is Aug 3, 2026
        assertEquals(LocalDate.of(2026, 8, 3), planBeforeStart!!.occurrenceDate)
        assertEquals(LocalDateTime.of(2026, 8, 3, 8, 50), planBeforeStart.fireDateTime)

        // Now suppose Dec 7 (Mon) is cancelled and Dec 14 (Mon) is a Holiday; semester ends Dec 15 (Tue)
        val nowDec6 = LocalDateTime.of(2026, 12, 6, 18, 0)
        val cancelledDec7 = Attendance(
            id = "a-cancel",
            classId = "s-mon",
            courseId = "c1",
            date = "2026-12-07",
            status = "cancelled",
            markedAt = "1"
        )
        val holidayDec14 = Holiday(
            id = "h-14",
            date = "2026-12-14",
            reason = "Reading Day",
            isAcademic = true
        )
        val skippedAll = AlarmScheduler.computeNextClassTrigger(
            session = mondaySession,
            course = course,
            activeSemester = activeSemester,
            attendances = listOf(cancelledDec7),
            holidays = listOf(holidayDec14),
            bufferMinutes = 10,
            now = nowDec6
        )
        assertNull("Both remaining Mondays before Dec 15 are cancelled/holiday, next Mon Dec 21 is past endDate", skippedAll)

        // If Dec 14 is NOT a holiday while Dec 7 IS cancelled -> jumps cleanly to Dec 14!
        val jumpsToNextWeek = AlarmScheduler.computeNextClassTrigger(
            session = mondaySession,
            course = course,
            activeSemester = activeSemester,
            attendances = listOf(cancelledDec7),
            holidays = emptyList(),
            bufferMinutes = 10,
            now = nowDec6
        )
        assertNotNull(jumpsToNextWeek)
        assertEquals(LocalDate.of(2026, 12, 14), jumpsToNextWeek!!.occurrenceDate)
    }

    @Test
    fun `prevents immediate re-fire during buffer window using minOccurrenceDate and schedules shifted and biweekly sessions`() {
        // Class starts 09:00 on Monday Dec 7, alarm just fired at 08:50, receiver reschedules for after Dec 7
        val firedAtBuffer = LocalDateTime.of(2026, 12, 7, 8, 50, 5)
        val nextPlan = AlarmScheduler.computeNextClassTrigger(
            session = mondaySession,
            course = course,
            activeSemester = activeSemester,
            attendances = emptyList(),
            holidays = emptyList(),
            bufferMinutes = 10,
            now = firedAtBuffer,
            minOccurrenceDate = LocalDate.of(2026, 12, 8)
        )
        assertNotNull(nextPlan)
        assertEquals(LocalDate.of(2026, 12, 14), nextPlan!!.occurrenceDate)

        // Biweekly session anchored on Nov 23 -> Dec 7 (14d), then Dec 21 (past Dec 15)
        val biweekly = mondaySession.copy(id = "s-bi", repeatMode = "bi-weekly", extraDate = "2026-11-23")
        val biPlan = AlarmScheduler.computeNextClassTrigger(
            session = biweekly,
            course = course,
            activeSemester = activeSemester,
            attendances = emptyList(),
            holidays = emptyList(),
            bufferMinutes = 10,
            now = LocalDateTime.of(2026, 11, 24, 10, 0)
        )
        assertEquals(LocalDate.of(2026, 12, 7), biPlan?.occurrenceDate)

        // Shifted class onto Wednesday Dec 9 at 15:00 triggers on shifted date/time
        val shifted = Attendance(
            id = "att-shift",
            classId = "s-mon",
            courseId = "c1",
            date = "2026-12-07",
            status = "shifted",
            markedAt = "1",
            shiftedToDate = "2026-12-09",
            shiftedStartTime = "15:00",
            shiftedEndTime = "16:00",
            shiftedRoom = "B20"
        )
        val shiftedPlans = AlarmScheduler.computeShiftedClassTriggers(
            classes = listOf(mondaySession),
            courses = listOf(course),
            activeSemester = activeSemester,
            attendances = listOf(shifted),
            holidays = emptyList(),
            bufferMinutes = 15,
            now = LocalDateTime.of(2026, 12, 7, 10, 0)
        )
        assertEquals(1, shiftedPlans.size)
        assertEquals(LocalDateTime.of(2026, 12, 9, 14, 45), shiftedPlans.first().fireDateTime)
        assertTrue(shiftedPlans.first().message.contains("B20"))
    }

    @Test
    fun `filters inactive semester exams and verifies live countdown respects semester endDate`() {
        val otherSemExam = Exam(
            id = 99L,
            title = "Old Sem Exam",
            examType = "Final",
            courseId = "c1",
            examDate = "2026-12-10",
            examTime = "10:00",
            semesterId = "sem-old",
            reminderMinutesBefore = 60
        )
        val examPlans = AlarmScheduler.computeExamReminderTriggers(
            exams = listOf(otherSemExam),
            courses = listOf(course),
            activeSemester = activeSemester,
            enabled = true,
            now = LocalDateTime.of(2026, 12, 7, 8, 0)
        )
        assertTrue(examPlans.isEmpty())

        val liveAfterEnd = LiveClassNotificationUpdater.computeLiveClassNotificationState(
            now = LocalDateTime.of(2026, 12, 21, 9, 10),
            zoneId = ZoneId.of("UTC"),
            activeSemester = activeSemester,
            classes = listOf(mondaySession),
            courses = listOf(course),
            todayAttendances = emptyList(),
            todayHolidays = emptyList()
        )
        assertNull(liveAfterEnd)
    }

    @Test
    fun `study mode skips cancelled or holiday slots, supports shifted classes, and uses isolated digest ID`() {
        assertEquals(18_000_001, AlarmScheduler.digestNotificationId())
        assertEquals(LocalTime.of(14, 30), AlarmScheduler.parseLocalTime("02:30 PM"))

        val s1 = ClassSession(
            id = "s-cancelled",
            courseId = "c1",
            dayOfWeek = "monday",
            startTime = "09:00 AM",
            endTime = "10:00 AM",
            room = "L1",
            semesterId = "sem-5"
        )
        val s2 = ClassSession(
            id = "s-shifted-src",
            courseId = "c1",
            dayOfWeek = "sunday",
            startTime = "10:00 AM",
            endTime = "11:00 AM",
            room = "L2",
            semesterId = "sem-5"
        )
        val cancelledToday = Attendance(
            id = "att-cancel",
            classId = "s-cancelled",
            courseId = "c1",
            date = "2026-12-07",
            status = "cancelled",
            markedAt = "2026-12-07T07:00:00Z"
        )
        val shiftedToToday = Attendance(
            id = "att-shift",
            classId = "s-shifted-src",
            courseId = "c1",
            date = "2026-12-06",
            status = "shifted",
            markedAt = "2026-12-06T07:00:00Z",
            shiftedToDate = "2026-12-07",
            shiftedStartTime = "14:00",
            shiftedEndTime = "15:00",
            shiftedRoom = "L9"
        )

        val (muteNow, triggers) = AlarmScheduler.computeStudyModeBlockTriggers(
            classes = listOf(s1, s2),
            activeSemester = activeSemester,
            holidays = emptyList(),
            dndBufferMinutes = 5,
            now = LocalDateTime.of(2026, 12, 7, 14, 15),
            attendances = listOf(cancelledToday, shiftedToToday)
        )

        val todayTriggers = triggers.filter { it.fireDateTime.toLocalDate() == LocalDate.of(2026, 12, 7) }
        assertTrue(muteNow)
        assertEquals(1, todayTriggers.size)
        assertEquals("unmute", todayTriggers.first().action)
        assertEquals(LocalDateTime.of(2026, 12, 7, 15, 0), todayTriggers.first().fireDateTime)

        val (_, holidayTriggers) = AlarmScheduler.computeStudyModeBlockTriggers(
            classes = listOf(s1, s2),
            activeSemester = activeSemester,
            holidays = listOf(Holiday(id = "h1", date = "2026-12-07", reason = "Break", isAcademic = true)),
            dndBufferMinutes = 5,
            now = LocalDateTime.of(2026, 12, 7, 14, 15),
            attendances = listOf(cancelledToday, shiftedToToday)
        )
        assertTrue(holidayTriggers.none { it.fireDateTime.toLocalDate() == LocalDate.of(2026, 12, 7) })
    }
}
