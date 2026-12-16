package com.anish18.classflow

import com.anish18.classflow.core.alarm.LiveClassNotificationUpdater
import com.anish18.classflow.core.data.model.Attendance
import com.anish18.classflow.core.data.model.ClassSession
import com.anish18.classflow.core.data.model.Course
import com.anish18.classflow.core.data.model.Holiday
import com.anish18.classflow.core.data.model.Semester
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class LiveClassNotificationUpdaterTest {

    private val zone = ZoneId.of("UTC")
    private val semester = Semester(
        id = "sem1",
        name = "Autumn",
        startDate = "2026-08-01",
        endDate = "2026-12-31",
        isActive = true
    )
    private val course1 = Course(
        id = "c1",
        name = "Computational Methods",
        shortName = "EP-302",
        professor = "Dr. Roy",
        room = "A17-1C",
        color = "#E91E63",
        semesterId = "sem1"
    )
    private val course2 = Course(
        id = "c2",
        name = "Design of Algorithms",
        shortName = "CS-212",
        professor = "Dr. Sood",
        room = "A13-1A",
        color = "#00BCD4",
        semesterId = "sem1"
    )
    private val session1 = ClassSession(
        id = "s1",
        courseId = "c1",
        dayOfWeek = "Monday",
        startTime = "08:00",
        endTime = "08:50",
        room = "A17-1C",
        semesterId = "sem1"
    )
    private val session2 = ClassSession(
        id = "s2",
        courseId = "c2",
        dayOfWeek = "Monday",
        startTime = "09:00",
        endTime = "09:50",
        room = "A13-1A",
        semesterId = "sem1"
    )

    @Test
    fun `computes active class countdown and next class preview`() {
        val now = LocalDateTime.of(2026, 12, 7, 8, 32) // Monday during session1
        val state = LiveClassNotificationUpdater.computeLiveClassNotificationState(
            now = now,
            zoneId = zone,
            activeSemester = semester,
            classes = listOf(session1, session2),
            courses = listOf(course1, course2),
            todayAttendances = emptyList(),
            todayHolidays = emptyList()
        )
        assertNotNull(state)
        assertEquals("s1", state?.classId)
        assertEquals("EP-302 • Computational Methods", state?.title)
        assertEquals("Room A17-1C • Next: CS-212 • A13-1A at 09:00", state?.subtitle)
        assertEquals(18L * 60_000L, state?.durationMillis)
    }

    @Test
    fun `skips cancelled class and academic holiday for live countdown`() {
        val now = LocalDateTime.of(2026, 12, 7, 8, 32)
        val cancelled = Attendance(
            id = "a1",
            classId = "s1",
            courseId = "c1",
            date = "2026-12-07",
            status = "cancelled",
            markedAt = "100"
        )
        val whenCancelled = LiveClassNotificationUpdater.computeLiveClassNotificationState(
            now = now,
            zoneId = zone,
            activeSemester = semester,
            classes = listOf(session1, session2),
            courses = listOf(course1, course2),
            todayAttendances = listOf(cancelled),
            todayHolidays = emptyList()
        )
        assertNull(whenCancelled)

        val holiday = Holiday(id = "h1", date = "2026-12-07", reason = "Holiday", isAcademic = true)
        val whenHoliday = LiveClassNotificationUpdater.computeLiveClassNotificationState(
            now = now,
            zoneId = zone,
            activeSemester = semester,
            classes = listOf(session1, session2),
            courses = listOf(course1, course2),
            todayAttendances = emptyList(),
            todayHolidays = listOf(holiday)
        )
        assertNull(whenHoliday)
    }
}
