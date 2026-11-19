package com.anish18.classflow

import com.anish18.classflow.core.data.model.AttendanceStatus
import com.anish18.classflow.core.data.model.ClassSession
import com.anish18.classflow.core.data.model.isActiveOnDate
import com.anish18.classflow.core.data.util.normalizeDay
import com.anish18.classflow.core.designsystem.components.calculateBunkForecast
import com.anish18.classflow.core.designsystem.components.format24HourTime
import com.anish18.classflow.core.designsystem.components.formatDurationBadge
import com.anish18.classflow.core.designsystem.components.parseMinutesFromTimeString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class UiParityHelpersTest {

    @Test
    fun `calculateBunkForecast computes safe bunks and recovery targets accurately across goal slider range`() {
        // 0 classes held -> Target badge
        val empty = calculateBunkForecast(attended = 0, held = 0, targetGoal = 80)
        assertEquals("Target 80%", empty.badgeText)
        assertEquals(0, empty.safeBunks)
        assertEquals(0, empty.mustAttend)

        // 16 / 20 = 80%, goal 75% -> can safely skip 1 class (16/21 = 76.2% >= 75%)
        val safe = calculateBunkForecast(attended = 16, held = 20, targetGoal = 75)
        assertEquals("Safe +1", safe.badgeText)
        assertEquals(1, safe.safeBunks)
        assertEquals(0, safe.mustAttend)

        // Exact boundary 15 / 20 = 75%, goal 75% -> On Target (0 buffer)
        val exact = calculateBunkForecast(attended = 15, held = 20, targetGoal = 75)
        assertEquals("On Target", exact.badgeText)
        assertEquals(0, exact.safeBunks)
        assertEquals(0, exact.mustAttend)

        // Raising goal via slider to 85%: 16/20 (80%) must attend ceil((0.85*20 - 16)/0.15) = ceil(1/0.15) = 7
        val stricterGoal = calculateBunkForecast(attended = 16, held = 20, targetGoal = 85)
        assertEquals("Attend 7", stricterGoal.badgeText)
        assertEquals(7, stricterGoal.mustAttend)
    }

    @Test
    fun `time parsing and Option 1 split-time formatting handle 24h and 12h inputs`() {
        assertEquals(540, parseMinutesFromTimeString("09:00"))
        assertEquals(845, parseMinutesFromTimeString("02:05 PM"))
        assertEquals(0, parseMinutesFromTimeString("12:00 AM"))
        assertNull(parseMinutesFromTimeString("invalid"))

        assertEquals("14:30", format24HourTime("2:30 PM"))
        assertEquals("08:05", format24HourTime("8:05 AM"))
        assertEquals("50m", formatDurationBadge("09:00", "09:50"))
        assertEquals("1h 30m", formatDurationBadge("10:00 AM", "11:30 AM"))
        assertEquals("2h", formatDurationBadge("13:00", "15:00"))
    }

    @Test
    fun `attendance status and day normalization helpers handle case and aliases`() {
        assertTrue(AttendanceStatus.isAttended("present"))
        assertTrue(AttendanceStatus.isAttended("Attended"))
        assertTrue(AttendanceStatus.isAbsent("ABSENT"))
        assertTrue(AttendanceStatus.isCancelled("canceled"))
        assertTrue(AttendanceStatus.isShifted("shifted"))
        assertFalse(AttendanceStatus.isAttended(null))

        assertEquals("Monday", "mon".normalizeDay())
        assertEquals("Thursday", "THURSDAY".normalizeDay())
    }

    @Test
    fun `class session weekly and one-time activation matches date cleanly`() {
        val monday = LocalDate.of(2026, 12, 7) // Monday
        val tuesday = LocalDate.of(2026, 12, 8)

        val weekly = ClassSession(
            id = "s1",
            courseId = "c1",
            dayOfWeek = "Monday",
            startTime = "09:00",
            endTime = "09:50",
            room = "A13",
            semesterId = "sem1",
            repeatMode = "weekly"
        )
        assertTrue(weekly.isActiveOnDate(monday))
        assertFalse(weekly.isActiveOnDate(tuesday))

        val extra = ClassSession(
            id = "s2",
            courseId = "c1",
            dayOfWeek = "Tuesday",
            startTime = "16:00",
            endTime = "17:00",
            room = "B12",
            semesterId = "sem1",
            isExtra = true,
            extraDate = "2026-12-08",
            repeatMode = "once"
        )
        assertFalse(extra.isActiveOnDate(monday))
        assertTrue(extra.isActiveOnDate(tuesday))
    }
}
