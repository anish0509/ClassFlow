package com.anish18.classflow.core.data.util

import com.anish18.classflow.core.data.model.Attendance
import com.anish18.classflow.core.data.model.AttendanceStatus
import com.anish18.classflow.core.data.model.ClassSession
import com.anish18.classflow.core.data.model.Course
import com.anish18.classflow.core.data.model.Exam
import com.anish18.classflow.core.data.model.Holiday
import com.anish18.classflow.core.data.model.SyllabusTopic
import com.anish18.classflow.core.data.model.Task
import com.anish18.classflow.core.data.model.isActiveOnDate
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.ChronoUnit
import java.util.UUID
import kotlin.math.ceil

object RevisionPlanScheduler {

    const val DEFAULT_MAX_TASKS = 12
    private const val DEFAULT_EXAM_DURATION_MIN = 90

    data class RevisionPlanResult(
        val tasks: List<Task>,
        val truncatedCount: Int
    )

    private data class TimeBlock(val startMin: Int, val endMin: Int)

    fun planRevisionTasks(
        today: LocalDate,
        nowTime: LocalTime,
        course: Course,
        topics: List<SyllabusTopic>,
        courseExams: List<Exam>,
        allClasses: List<ClassSession>,
        allAttendance: List<Attendance>,
        existingTasks: List<Task>,
        holidays: List<Holiday>,
        targetExamId: String? = null
    ): List<Task> = planRevisionTasksWithMeta(
        today = today,
        nowTime = nowTime,
        course = course,
        topics = topics,
        courseExams = courseExams,
        allClasses = allClasses,
        allAttendance = allAttendance,
        existingTasks = existingTasks,
        holidays = holidays,
        targetExamId = targetExamId,
        maxTasks = DEFAULT_MAX_TASKS
    ).tasks

    fun planRevisionTasksWithMeta(
        today: LocalDate,
        nowTime: LocalTime,
        course: Course,
        topics: List<SyllabusTopic>,
        courseExams: List<Exam>,
        allClasses: List<ClassSession>,
        allAttendance: List<Attendance>,
        existingTasks: List<Task>,
        holidays: List<Holiday>,
        targetExamId: String? = null,
        maxTasks: Int = DEFAULT_MAX_TASKS
    ): RevisionPlanResult {
        val incomplete = topics.filter { !it.isCompleted }.sortedWith(
            compareBy<SyllabusTopic> { it.sortOrder }.thenBy { it.unitTitle }.thenBy { it.topicTitle }
        )
        val targeted = if (targetExamId != null) {
            // Only fall back to all incomplete topics if zero topics are linked to the target exam.
            val hasLinkedTopics = topics.any { it.linkedExamId == targetExamId }
            if (hasLinkedTopics) {
                incomplete.filter { it.linkedExamId == targetExamId }
            } else {
                incomplete
            }
        } else {
            incomplete
        }

        val todayStr = today.toString()
        val courseLabel = course.shortName.ifBlank { course.name }

        // Avoid duplicating already-pending revision blocks for the same topic
        val existingRevisionTitles = existingTasks
            .filter { !it.status.equals("completed", ignoreCase = true) }
            .map { it.title.trim().lowercase() }
            .toSet()

        val allCandidates = targeted.filter { topic ->
            val titleKey = "revise $courseLabel: ${topic.topicTitle}".trim().lowercase()
            titleKey !in existingRevisionTitles
        }
        val safeMax = maxTasks.coerceAtLeast(1)
        val truncatedCount = (allCandidates.size - safeMax).coerceAtLeast(0)
        val candidates = allCandidates.take(safeMax)

        if (candidates.isEmpty()) return RevisionPlanResult(emptyList(), truncatedCount = 0)

        val selectedExam = (if (targetExamId != null) {
            courseExams.firstOrNull { it.id.toString() == targetExamId }
        } else {
            null
        }) ?: courseExams
            .filter { !it.isCompleted && it.examDate >= todayStr }
            .sortedBy { it.examDate }
            .firstOrNull()

        val examDate = selectedExam?.examDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        val horizonDays = if (examDate != null && !examDate.isBefore(today)) {
            val daysUntil = ChronoUnit.DAYS.between(today, examDate).toInt()
            val studyEnd = if (daysUntil >= 1) daysUntil - 1 else 0
            (studyEnd + 1).coerceIn(1, 21)
        } else {
            7
        }

        val academicHolidayDates = holidays.filter { it.isAcademic }.map { it.date.trim() }.toHashSet()
        val sessionById = allClasses.associateBy { it.id }

        data class DaySlots(val date: LocalDate, val slots: MutableList<TimeBlock>)

        val daySlots = mutableListOf<DaySlots>()
        for (offset in 0 until horizonDays) {
            val date = today.plusDays(offset.toLong())
            val dateStr = date.toString()
            if (academicHolidayDates.contains(dateStr)) continue

            val busy = mutableListOf<TimeBlock>()
            val todayAtt = allAttendance
                .filter { it.date.trim() == dateStr }
                .mapNotNull { att -> att.classId?.let { it to att } }
                .toMap()

            for (session in allClasses) {
                if (!session.isActiveOnDate(date)) continue
                val status = todayAtt[session.id]?.status
                if (AttendanceStatus.isCancelled(status) ||
                    AttendanceStatus.isHoliday(status) ||
                    AttendanceStatus.isShifted(status)
                ) {
                    continue
                }
                val s = TimeParser.parseMinutesOrNull(session.startTime) ?: continue
                val e = TimeParser.parseMinutesOrNull(session.endTime) ?: continue
                if (e > s) busy += TimeBlock(s, e)
            }

            for (att in allAttendance) {
                if (!AttendanceStatus.isShifted(att.status) || att.shiftedToDate?.trim() != dateStr) continue
                val session = att.classId?.let { sessionById[it] } ?: continue
                val s = TimeParser.parseMinutesOrNull(att.shiftedStartTime ?: session.startTime) ?: continue
                val e = TimeParser.parseMinutesOrNull(att.shiftedEndTime ?: session.endTime) ?: continue
                if (e > s) busy += TimeBlock(s, e)
            }

            // Block scheduled exams as busy slots so revision tasks never overlap exams.
            for (exam in courseExams) {
                if (exam.isCompleted || exam.examDate.trim() != dateStr) continue
                val s = TimeParser.parseMinutesOrNull(exam.examTime) ?: continue
                busy += TimeBlock(s, (s + DEFAULT_EXAM_DURATION_MIN).coerceAtMost(23 * 60 + 50))
            }

            for (task in existingTasks) {
                if (task.status.equals("completed", ignoreCase = true) || task.dueDate?.trim() != dateStr) continue
                val s = task.dueTime?.let { TimeParser.parseMinutesOrNull(it) } ?: continue
                busy += TimeBlock(s, (s + 45).coerceAtMost(23 * 60 + 50))
            }

            val windowStart = if (offset == 0) {
                maxOf(8 * 60, (nowTime.hour * 60 + nowTime.minute) + 15)
            } else {
                8 * 60
            }
            val windowEnd = 21 * 60 + 30
            if (windowStart >= windowEnd) continue

            val free = extractFreeSlots(busy, windowStart, windowEnd, minDurationMin = 30).toMutableList()
            if (free.isNotEmpty()) {
                daySlots += DaySlots(date, free)
            }
        }

        if (daySlots.isEmpty()) return RevisionPlanResult(emptyList(), truncatedCount = truncatedCount)

        val result = mutableListOf<Task>()
        val perDayCap = maxOf(2, ceil(candidates.size.toDouble() / daySlots.size.toDouble()).toInt())
        // Count BOTH timed and untimed pending tasks toward the daily load cap.
        val scheduledPerDay = IntArray(daySlots.size) { idx ->
            val dateStr = daySlots[idx].date.toString()
            existingTasks.count {
                !it.status.equals("completed", ignoreCase = true) && it.dueDate?.trim() == dateStr
            }
        }
        val daysUntilExam = examDate?.let { ChronoUnit.DAYS.between(today, it) }
        val nearExam = selectedExam != null && daysUntilExam != null && daysUntilExam in 0L..5L
        val priority = if (nearExam) "high" else "medium"
        val examNote = selectedExam?.let { " • Prep for ${it.title} (${it.examDate})" } ?: ""
        val nowTs = Instant.now().toString()

        fun placeTopicInDay(idx: Int, topic: SyllabusTopic, blockMinutes: Int): Boolean {
            val freeList = daySlots[idx].slots
            // First try gaps that fit the full requested duration; fall back to >=30m gaps
            // only with an accurately adjusted duration label.
            val fullIdx = freeList.indexOfFirst { (it.endMin - it.startMin) >= blockMinutes }
            val slotIdx = if (fullIdx >= 0) fullIdx else freeList.indexOfFirst { (it.endMin - it.startMin) >= 30 }
            if (slotIdx < 0) return false

            val chosen = freeList[slotIdx]
            val availableMinutes = chosen.endMin - chosen.startMin
            val allocatedMinutes = minOf(blockMinutes, availableMinutes)
            val usedEnd = (chosen.startMin + allocatedMinutes + 10).coerceAtMost(chosen.endMin)
            if (chosen.endMin - usedEnd >= 30) {
                freeList[slotIdx] = TimeBlock(usedEnd, chosen.endMin)
            } else {
                freeList.removeAt(slotIdx)
            }

            val durationLabel = if (allocatedMinutes < topic.estimatedMinutes) {
                "$allocatedMinutes min (partial of ${topic.estimatedMinutes} min)"
            } else {
                "$allocatedMinutes min"
            }

            result += Task(
                id = UUID.randomUUID().toString(),
                courseId = course.id,
                title = "Revise $courseLabel: ${topic.topicTitle}",
                description = "${topic.unitTitle} ($durationLabel)$examNote",
                dueDate = daySlots[idx].date.toString(),
                dueTime = TimeParser.formatMinutes(chosen.startMin),
                priority = priority,
                status = "pending",
                createdAt = nowTs
            )
            scheduledPerDay[idx]++
            return true
        }

        var dayCursor = 0
        for (topic in candidates) {
            val blockMinutes = topic.estimatedMinutes.coerceIn(30, 60)
            var placed = false

            for (attempt in 0 until daySlots.size) {
                val idx = (dayCursor + attempt) % daySlots.size
                if (scheduledPerDay[idx] >= perDayCap) continue
                if (placeTopicInDay(idx, topic, blockMinutes)) {
                    dayCursor = (idx + 1) % daySlots.size
                    placed = true
                    break
                }
            }

            // Second pass across least-loaded days if daily cap prevented placement
            if (!placed) {
                for (idx in daySlots.indices.sortedBy { scheduledPerDay[it] }) {
                    if (placeTopicInDay(idx, topic, blockMinutes)) {
                        break
                    }
                }
            }
        }

        return RevisionPlanResult(tasks = result, truncatedCount = truncatedCount)
    }

    private fun extractFreeSlots(
        busy: List<TimeBlock>,
        windowStart: Int,
        windowEnd: Int,
        minDurationMin: Int
    ): List<TimeBlock> {
        val clipped = busy
            .mapNotNull {
                val s = it.startMin.coerceIn(windowStart, windowEnd)
                val e = it.endMin.coerceIn(windowStart, windowEnd)
                if (e > s) TimeBlock(s, e) else null
            }
            .sortedBy { it.startMin }

        val merged = mutableListOf<TimeBlock>()
        for (block in clipped) {
            if (merged.isEmpty() || block.startMin > merged.last().endMin) {
                merged += block
            } else {
                val prev = merged.removeAt(merged.lastIndex)
                merged += TimeBlock(prev.startMin, maxOf(prev.endMin, block.endMin))
            }
        }

        val free = mutableListOf<TimeBlock>()
        var cursor = windowStart
        for (block in merged) {
            if (block.startMin - cursor >= minDurationMin) {
                free += TimeBlock(cursor, block.startMin)
            }
            cursor = maxOf(cursor, block.endMin)
        }
        if (windowEnd - cursor >= minDurationMin) {
            free += TimeBlock(cursor, windowEnd)
        }
        return free
    }
}
