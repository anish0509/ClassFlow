package com.anish18.classflow.core.data.util

import com.anish18.classflow.core.data.model.Attendance
import com.anish18.classflow.core.data.model.AttendanceStatus
import com.anish18.classflow.core.data.model.ClassSession
import com.anish18.classflow.core.data.model.Holiday
import com.anish18.classflow.core.data.model.isActiveOnDate
import com.anish18.classflow.core.data.model.parseMarkedAtEpochMillis
import java.time.LocalDate
import java.time.LocalTime

/**
 * Shared integer-precision attendance calculator to prevent floating-point drift
 * and keep UI, widgets, and AI summaries consistent.
 */
object AttendanceCalculator {

    data class AttendanceForecast(
        val attended: Int,
        val held: Int,
        val targetGoal: Int,
        val percentageRounded: Int,
        val safeBunks: Int,
        val mustAttend: Int,
        val isMeetingGoal: Boolean
    )

    data class CourseAttendanceSummary(
        val attended: Int,
        val absent: Int,
        val held: Int,
        val unmarkedPassed: Int,
        val targetGoal: Int,
        val percentageRounded: Int,
        val safeBunks: Int,
        val mustAttend: Int,
        val isMeetingGoal: Boolean
    )

    /** Half-up integer percentage rounding without floating-point drift. */
    fun calculatePercentageRounded(attended: Int, held: Int): Int {
        if (held <= 0) return 0
        val a = attended.coerceAtLeast(0).toLong()
        val h = held.toLong()
        return (((a * 200L) + h) / (2L * h)).toInt()
    }

    fun calculatePercentage(attended: Int, held: Int): Double {
        if (held <= 0) return 0.0
        return (attended.coerceAtLeast(0).toDouble() * 100.0) / held.toDouble()
    }

    fun forecast(attended: Int, held: Int, targetGoal: Int): AttendanceForecast {
        val goal = targetGoal.coerceIn(1, 100)
        val safeHeld = held.coerceAtLeast(0)
        val safeAttended = attended.coerceAtLeast(0)
        if (safeHeld == 0) {
            return AttendanceForecast(
                attended = 0,
                held = 0,
                targetGoal = goal,
                percentageRounded = 0,
                safeBunks = 0,
                mustAttend = 0,
                isMeetingGoal = true
            )
        }

        val pctRounded = calculatePercentageRounded(safeAttended, safeHeld)
        val lhs = safeAttended.toLong() * 100L
        val rhs = goal.toLong() * safeHeld.toLong()
        val meeting = lhs >= rhs

        return if (meeting) {
            val safeBunks = ((lhs - rhs) / goal.toLong()).toInt().coerceAtLeast(0)
            AttendanceForecast(
                attended = safeAttended,
                held = safeHeld,
                targetGoal = goal,
                percentageRounded = pctRounded,
                safeBunks = safeBunks,
                mustAttend = 0,
                isMeetingGoal = true
            )
        } else if (goal >= 100) {
            AttendanceForecast(
                attended = safeAttended,
                held = safeHeld,
                targetGoal = goal,
                percentageRounded = pctRounded,
                safeBunks = 0,
                mustAttend = 0,
                isMeetingGoal = false
            )
        } else {
            val deficit = rhs - lhs
            val denom = (100 - goal).toLong()
            val mustAttend = ((deficit + denom - 1L) / denom).toInt().coerceAtLeast(1)
            AttendanceForecast(
                attended = safeAttended,
                held = safeHeld,
                targetGoal = goal,
                percentageRounded = pctRounded,
                safeBunks = 0,
                mustAttend = mustAttend,
                isMeetingGoal = false
            )
        }
    }

    /**
     * Deduplicates attendance entries by (classId, date) keeping the latest markedAt.
     * Manual marks (classId == null) are retained separately.
     */
    fun deduplicateAttendance(records: List<Attendance>): List<Attendance> {
        val sorted = records.sortedByDescending { parseMarkedAtEpochMillis(it.markedAt) }
        val seenClassDates = HashSet<Pair<String, String>>()
        val result = ArrayList<Attendance>(sorted.size)
        for (record in sorted) {
            val classId = record.classId?.takeIf { it.isNotBlank() }
            if (classId == null) {
                result.add(record)
            } else if (seenClassDates.add(classId to record.date.trim())) {
                result.add(record)
            }
        }
        return result
    }

    /**
     * Computes attendance totals for a single course across [semesterStart]..min([today], [semesterEnd]).
     * - Respects `repeatMode` / `extraDate` via [ClassSession.isActiveOnDate].
     * - Respects `holiday.isAcademic` (non-academic holidays do NOT suppress scheduled classes).
     * - Deduplicates per `(classId, date)`.
     * - Handles unparseable class end times safely without marking future classes on `today` as passed.
     */
    fun computeCourseSummary(
        courseSessions: List<ClassSession>,
        courseAttendance: List<Attendance>,
        holidays: List<Holiday>,
        semesterStart: LocalDate?,
        semesterEnd: LocalDate?,
        targetGoal: Int,
        today: LocalDate = LocalDate.now(),
        nowTime: LocalTime = LocalTime.now()
    ): CourseAttendanceSummary {
        val deduped = deduplicateAttendance(courseAttendance)
        val academicHolidayDates = holidays.asSequence()
            .filter { it.isAcademic }
            .map { it.date.trim() }
            .toHashSet()

        val markedByClassDate = deduped
            .mapNotNull { att ->
                val classId = att.classId?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                (classId to att.date.trim()) to att
            }
            .toMap()

        var attended = 0
        var absent = 0
        var unmarkedPassed = 0

        // Count all explicitly marked present/absent records (including manual marks without classId),
        // skipping records marked on an academic holiday date.
        val sessionIds = courseSessions.map { it.id }.toHashSet()
        for (record in deduped) {
            val dateStr = record.date.trim()
            if (academicHolidayDates.contains(dateStr)) continue
            if (record.classId != null && record.classId !in sessionIds) continue
            when {
                AttendanceStatus.isAttended(record.status) -> attended++
                AttendanceStatus.isAbsent(record.status) -> absent++
            }
        }

        // Count passed scheduled occurrences with no mark yet within semester bounds.
        if (semesterStart != null && !semesterStart.isAfter(today)) {
            val endBound = if (semesterEnd != null && semesterEnd.isBefore(today)) semesterEnd else today
            val nowMinutes = nowTime.hour * 60 + nowTime.minute
            var cursor: LocalDate = semesterStart
            while (!cursor.isAfter(endBound)) {
                val dateStr = cursor.toString()
                if (!academicHolidayDates.contains(dateStr)) {
                    for (session in courseSessions) {
                        if (!session.isActiveOnDate(cursor)) continue
                        if (markedByClassDate.containsKey(session.id to dateStr)) continue
                        val hasPassed = if (cursor.isBefore(today)) {
                            true
                        } else {
                            // Unparseable times safely return null -> NOT marked passed
                            val endMinutes = TimeParser.parseMinutesOrNull(session.endTime)
                            endMinutes != null && nowMinutes >= endMinutes
                        }
                        if (hasPassed) {
                            unmarkedPassed++
                        }
                    }
                }
                cursor = cursor.plusDays(1)
            }
        }

        val held = attended + absent
        val fc = forecast(attended = attended, held = held, targetGoal = targetGoal)
        return CourseAttendanceSummary(
            attended = attended,
            absent = absent,
            held = held,
            unmarkedPassed = unmarkedPassed,
            targetGoal = fc.targetGoal,
            percentageRounded = fc.percentageRounded,
            safeBunks = fc.safeBunks,
            mustAttend = fc.mustAttend,
            isMeetingGoal = fc.isMeetingGoal
        )
    }
}
