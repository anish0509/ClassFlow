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
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.ChronoUnit
import java.util.UUID
import kotlin.math.ceil

object RevisionPlanScheduler {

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
    ): List<Task> {
        val incomplete = topics.filter { !it.isCompleted }.sortedWith(
            compareBy<SyllabusTopic> { it.sortOrder }.thenBy { it.unitTitle }.thenBy { it.topicTitle }
        )
        val targeted = if (targetExamId != null) {
            val linkedOnly = incomplete.filter { it.linkedExamId == targetExamId }
            linkedOnly.ifEmpty { incomplete }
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

        val candidates = targeted.filter { topic ->
            val titleKey = "revise $courseLabel: ${topic.topicTitle}".trim().lowercase()
            titleKey !in existingRevisionTitles
        }.take(12)

        if (candidates.isEmpty()) return emptyList()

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

        val academicHolidayDates = holidays.filter { it.isAcademic }.map { it.date }.toHashSet()
        val sessionById = allClasses.associateBy { it.id }

        data class DaySlots(val date: LocalDate, val slots: MutableList<TimeBlock>)

        val daySlots = mutableListOf<DaySlots>()
        for (offset in 0 until horizonDays) {
            val date = today.plusDays(offset.toLong())
            val dateStr = date.toString()
            if (academicHolidayDates.contains(dateStr)) continue

            val busy = mutableListOf<TimeBlock>()
            val todayAtt = allAttendance.filter { it.date == dateStr }.associateBy { it.classId }

            for (session in allClasses) {
                if (!session.isActiveOnDate(date)) continue
                val status = todayAtt[session.id]?.status
                if (AttendanceStatus.isCancelled(status) ||
                    AttendanceStatus.isHoliday(status) ||
                    AttendanceStatus.isShifted(status)
                ) {
                    continue
                }
                val s = parseMinutes(session.startTime) ?: continue
                val e = parseMinutes(session.endTime) ?: continue
                if (e > s) busy += TimeBlock(s, e)
            }

            for (att in allAttendance) {
                if (!AttendanceStatus.isShifted(att.status) || att.shiftedToDate != dateStr) continue
                val session = sessionById[att.classId] ?: continue
                val s = parseMinutes(att.shiftedStartTime ?: session.startTime) ?: continue
                val e = parseMinutes(att.shiftedEndTime ?: session.endTime) ?: continue
                if (e > s) busy += TimeBlock(s, e)
            }

            for (task in existingTasks) {
                if (task.status.equals("completed", ignoreCase = true) || task.dueDate != dateStr) continue
                val s = task.dueTime?.let { parseMinutes(it) } ?: continue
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

        if (daySlots.isEmpty()) return emptyList()

        val result = mutableListOf<Task>()
        val perDayCap = maxOf(2, ceil(candidates.size.toDouble() / daySlots.size.toDouble()).toInt())
        val scheduledPerDay = IntArray(daySlots.size) { 0 }
        val nearExam = selectedExam != null && ChronoUnit.DAYS.between(today, examDate ?: today) <= 5L
        val priority = if (nearExam) "high" else "medium"
        val examNote = selectedExam?.let { " • Prep for ${it.title} (${it.examDate})" } ?: ""
        val nowTs = System.currentTimeMillis().toString()

        var dayCursor = 0
        for (topic in candidates) {
            val blockMinutes = topic.estimatedMinutes.coerceIn(30, 60)
            var placed = false

            for (attempt in 0 until daySlots.size) {
                val idx = (dayCursor + attempt) % daySlots.size
                if (scheduledPerDay[idx] >= perDayCap) continue
                val freeList = daySlots[idx].slots
                val slotIdx = freeList.indexOfFirst { (it.endMin - it.startMin) >= blockMinutes }
                    .let { if (it >= 0) it else freeList.indexOfFirst { block -> (block.endMin - block.startMin) >= 30 } }
                if (slotIdx < 0) continue

                val chosen = freeList[slotIdx]
                val usedEnd = (chosen.startMin + blockMinutes + 10).coerceAtMost(chosen.endMin)
                if (chosen.endMin - usedEnd >= 30) {
                    freeList[slotIdx] = TimeBlock(usedEnd, chosen.endMin)
                } else {
                    freeList.removeAt(slotIdx)
                }

                result += Task(
                    id = UUID.randomUUID().toString(),
                    courseId = course.id,
                    title = "Revise $courseLabel: ${topic.topicTitle}",
                    description = "${topic.unitTitle} (${topic.estimatedMinutes} min)$examNote",
                    dueDate = daySlots[idx].date.toString(),
                    dueTime = formatMinutes(chosen.startMin),
                    priority = priority,
                    status = "pending",
                    createdAt = nowTs
                )
                scheduledPerDay[idx]++
                dayCursor = (idx + 1) % daySlots.size
                placed = true
                break
            }

            // Second pass ignoring perDayCap if earlier pass spread exhausted
            if (!placed) {
                for (idx in daySlots.indices) {
                    val freeList = daySlots[idx].slots
                    val slotIdx = freeList.indexOfFirst { (it.endMin - it.startMin) >= 30 }
                    if (slotIdx < 0) continue
                    val chosen = freeList[slotIdx]
                    val usedEnd = (chosen.startMin + 40).coerceAtMost(chosen.endMin)
                    if (chosen.endMin - usedEnd >= 30) {
                        freeList[slotIdx] = TimeBlock(usedEnd, chosen.endMin)
                    } else {
                        freeList.removeAt(slotIdx)
                    }
                    result += Task(
                        id = UUID.randomUUID().toString(),
                        courseId = course.id,
                        title = "Revise $courseLabel: ${topic.topicTitle}",
                        description = "${topic.unitTitle} (${topic.estimatedMinutes} min)$examNote",
                        dueDate = daySlots[idx].date.toString(),
                        dueTime = formatMinutes(chosen.startMin),
                        priority = priority,
                        status = "pending",
                        createdAt = nowTs
                    )
                    break
                }
            }
        }

        return result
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

    private fun parseMinutes(raw: String): Int? {
        val trimmed = raw.trim().uppercase()
        val isPm = trimmed.endsWith("PM")
        val isAm = trimmed.endsWith("AM")
        val clean = trimmed.replace("AM", "").replace("PM", "").trim()
        val parts = clean.split(":")
        if (parts.size < 2) return null
        var h = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        if (isPm && h < 12) h += 12
        if (isAm && h == 12) h = 0
        return if (h in 0..23 && m in 0..59) h * 60 + m else null
    }

    private fun formatMinutes(totalMin: Int): String {
        val clamped = totalMin.coerceIn(0, 23 * 60 + 59)
        return String.format(java.util.Locale.US, "%02d:%02d", clamped / 60, clamped % 60)
    }
}
