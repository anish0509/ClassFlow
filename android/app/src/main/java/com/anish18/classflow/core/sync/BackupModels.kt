package com.anish18.classflow.core.sync

import com.anish18.classflow.core.data.model.Attendance
import com.anish18.classflow.core.data.model.ClassSession
import com.anish18.classflow.core.data.model.Course
import com.anish18.classflow.core.data.model.Exam
import com.anish18.classflow.core.data.model.Holiday
import com.anish18.classflow.core.data.model.Semester
import com.anish18.classflow.core.data.model.SyllabusTopic
import com.anish18.classflow.core.data.model.Task

data class BackupMetadata(
    val schemaVersion: String = "1.0",
    val appVersion: String = "1.0.0",
    val exportedAt: Long
)

data class MinifiedBackupData(
    val sem: List<Semester>,
    val crs: List<Course>,
    val cls: List<ClassSession>,
    val att: List<Attendance>,
    val tsk: List<Task>,
    val hol: List<Holiday>? = emptyList(),
    val exm: List<Exam>? = emptyList(),
    val syl: List<SyllabusTopic>? = emptyList()
)

data class UnifiedBackupPayload(
    val metadata: BackupMetadata,
    val checksum: String,
    val data: MinifiedBackupData
)
