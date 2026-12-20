package com.anish18.classflow

import com.anish18.classflow.core.data.model.Course
import com.anish18.classflow.core.data.model.Semester
import com.anish18.classflow.core.data.model.SyllabusTopic
import com.anish18.classflow.core.data.util.AttachmentStorage
import com.anish18.classflow.core.data.util.TimeParser
import com.anish18.classflow.core.sync.AutoBackupManager
import com.google.gson.JsonParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupAndCoreTest {

    @Test
    fun `unified backup JSON includes syllabus topics cleanly`() {
        val sem = Semester("sem1", "Fall", "2026-08-01", "2026-12-20", isActive = true)
        val course = Course("c1", "Algorithms", "CS-212", "Sood", 4, "A13", "#00BCD4", "sem1")
        val topic = SyllabusTopic("t1", "c1", "Unit 1", "Dynamic Programming", isCompleted = false, sortOrder = 0)
        val json = AutoBackupManager.buildUnifiedBackupJson(
            semesters = listOf(sem),
            courses = listOf(course),
            classes = emptyList(),
            attendance = emptyList(),
            tasks = emptyList(),
            holidays = emptyList(),
            exams = emptyList(),
            syllabusTopics = listOf(topic)
        )
        assertTrue(json.contains("\"syl\""))
        assertTrue(json.contains("Dynamic Programming"))
    }

    @Test
    fun `normalizedJsonString escapes strings including control chars and normalizes numbers identically to iOS`() {
        val raw = "{\"b\":4.0,\"a\":\"Quote \\\"hi\\\"\\nBackslash \\\\ Tab \\t Ctrl \\u0007\"}"
        val normalized = AutoBackupManager.normalizedJsonString(JsonParser.parseString(raw))
        assertEquals(
            "{\"a\":\"Quote \\\"hi\\\"\\nBackslash \\\\ Tab \\t Ctrl \\u0007\",\"b\":4}",
            normalized
        )
    }

    @Test
    fun `TimeParser strictly validates 24h and 12h AM PM times`() {
        assertEquals(540, TimeParser.parseMinutesOrNull("09:00"))
        assertEquals(0, TimeParser.parseMinutesOrNull("12:00 AM"))
        assertEquals(720, TimeParser.parseMinutesOrNull("12:00 PM"))
        assertEquals(840, TimeParser.parseMinutesOrNull("2:00 PM"))
        assertNull(TimeParser.parseMinutesOrNull("13:00 PM"))
        assertNull(TimeParser.parseMinutesOrNull("25:99"))
    }

    @Test
    fun `AttachmentStorage rejects path traversal course IDs and filenames`() {
        assertFalse(AttachmentStorage.isValidCourseId("../databases"))
        assertFalse(AttachmentStorage.isValidCourseId("a/b"))
        assertTrue(AttachmentStorage.isValidCourseId("cs-305_fall"))
        val safeName = AttachmentStorage.sanitizeFileName("../../evil/notes?.pdf")
        assertFalse(safeName.contains(".."))
        assertFalse(safeName.contains("/"))
    }
}
