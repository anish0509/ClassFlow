package com.anish18.classflow

import com.anish18.classflow.core.sync.AutoBackupManager
import com.anish18.classflow.core.sync.LanSyncCrypto
import com.anish18.classflow.core.data.model.Course
import com.anish18.classflow.core.data.model.Semester
import com.anish18.classflow.core.data.model.SyllabusTopic
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LanSyncAndBackupTest {

    @Test
    fun `encryptPacket and decryptPacket round-trip AES-256-GCM payload and reject wrong sync code`() {
        val secretJson = """{"senderDevice":"iPhone","coursesCount":3,"backupPayload":"CF1:abc"}""".toByteArray(Charsets.UTF_8)
        val packet = LanSyncCrypto.encryptPacket(secretJson, "482915")

        val header = String(packet.copyOfRange(0, 4), Charsets.UTF_8)
        assertEquals("CFS1", header)

        val decrypted = LanSyncCrypto.decryptPacket(packet, "482915")
        assertArrayEquals(secretJson, decrypted)

        var wrongCodeFailed = false
        try {
            LanSyncCrypto.decryptPacket(packet, "111111")
        } catch (_: Exception) {
            wrongCodeFailed = true
        }
        assertTrue(wrongCodeFailed)
    }

    @Test
    fun `pairing URI encodes and parses endpoint cleanly`() {
        val uri = LanSyncCrypto.buildPairingUri("192.168.1.42", 51423, "903124")
        assertEquals("classflow://sync?host=192.168.1.42&port=51423&code=903124", uri)
        val parsed = LanSyncCrypto.parsePairingUri(uri)
        assertNotNull(parsed)
        assertEquals("192.168.1.42", parsed?.host)
        assertEquals(51423, parsed?.port)
        assertEquals("903124", parsed?.code)
    }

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
}
