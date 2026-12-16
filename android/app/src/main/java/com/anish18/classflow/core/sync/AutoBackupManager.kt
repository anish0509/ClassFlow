package com.anish18.classflow.core.sync

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import com.anish18.classflow.core.data.model.Attendance
import com.anish18.classflow.core.data.model.ClassSession
import com.anish18.classflow.core.data.model.Course
import com.anish18.classflow.core.data.model.Exam
import com.anish18.classflow.core.data.model.Holiday
import com.anish18.classflow.core.data.model.Semester
import com.anish18.classflow.core.data.model.SyllabusTopic
import com.anish18.classflow.core.data.model.Task
import com.anish18.classflow.features.settings.BackupMetadata
import com.anish18.classflow.features.settings.MinifiedBackupData
import com.anish18.classflow.features.settings.SettingsViewModel
import com.anish18.classflow.features.settings.UnifiedBackupPayload
import com.google.gson.Gson
import com.google.gson.JsonElement
import java.io.File
import java.security.MessageDigest
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

object AutoBackupManager {

    private const val LOCAL_DIR = "auto_backups"
    private const val MAX_ROTATING_FILES = 3

    fun buildUnifiedBackupJson(
        semesters: List<Semester>,
        courses: List<Course>,
        classes: List<ClassSession>,
        attendance: List<Attendance>,
        tasks: List<Task>,
        holidays: List<Holiday>,
        exams: List<Exam>,
        syllabusTopics: List<SyllabusTopic>,
        exportedAtMs: Long = System.currentTimeMillis()
    ): String {
        val minData = MinifiedBackupData(
            sem = semesters,
            crs = courses,
            cls = classes,
            att = attendance,
            tsk = tasks,
            hol = holidays,
            exm = exams,
            syl = syllabusTopics
        )
        val gson = Gson()
        val jsonTree = gson.toJsonTree(minData)
        val normalized = normalizedJsonString(jsonTree)
        val checksum = sha256Hex(normalized)
        val payload = UnifiedBackupPayload(
            metadata = BackupMetadata(exportedAt = exportedAtMs),
            checksum = checksum,
            data = minData
        )
        return gson.toJson(payload)
    }

    fun normalizedJsonString(element: JsonElement): String = when {
        element.isJsonObject -> {
            val obj = element.asJsonObject
            obj.keySet().sorted().joinToString(",", "{", "}") { key ->
                "\"$key\":${normalizedJsonString(obj.get(key))}"
            }
        }
        element.isJsonArray -> {
            val arr = element.asJsonArray
            (0 until arr.size()).joinToString(",", "[", "]") { idx ->
                normalizedJsonString(arr.get(idx))
            }
        }
        element.isJsonPrimitive -> {
            val primitive = element.asJsonPrimitive
            when {
                primitive.isString -> "\"${primitive.asString}\""
                primitive.isBoolean -> primitive.asBoolean.toString()
                primitive.isNumber -> {
                    val num = primitive.asNumber
                    if (num.toDouble() == num.toLong().toDouble()) num.toLong().toString() else num.toString()
                }
                else -> primitive.toString()
            }
        }
        else -> "null"
    }

    fun sha256Hex(content: String): String {
        return try {
            val digest = MessageDigest.getInstance("SHA-256")
            digest.digest(content.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
        } catch (_: Exception) {
            ""
        }
    }

    fun writeBackupSnapshot(
        context: Context,
        compressedCf1Payload: String,
        folderTreeUriStr: String?
    ): File? {
        return try {
            val dir = File(context.filesDir, LOCAL_DIR).apply { mkdirs() }
            val stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"))
            val latestFile = File(dir, "classflow_latest.cf1")
            latestFile.writeText(compressedCf1Payload, Charsets.UTF_8)

            val datedFile = File(dir, "classflow_backup_$stamp.cf1")
            datedFile.writeText(compressedCf1Payload, Charsets.UTF_8)

            val datedFiles = dir.listFiles { f ->
                f.isFile && f.name.startsWith("classflow_backup_") && f.name.endsWith(".cf1")
            }?.sortedByDescending { it.lastModified() }.orEmpty()
            datedFiles.drop(MAX_ROTATING_FILES).forEach { runCatching { it.delete() } }

            if (!folderTreeUriStr.isNullOrBlank()) {
                writeToSafFolder(context, folderTreeUriStr, "classflow_auto_latest.cf1", compressedCf1Payload)
            }
            latestFile
        } catch (e: Exception) {
            android.util.Log.e("AutoBackupManager", "Failed writing auto-backup", e)
            null
        }
    }

    fun exportCompressedCf1(
        semesters: List<Semester>,
        courses: List<Course>,
        classes: List<ClassSession>,
        attendance: List<Attendance>,
        tasks: List<Task>,
        holidays: List<Holiday>,
        exams: List<Exam>,
        syllabusTopics: List<SyllabusTopic>,
        exportedAtMs: Long = System.currentTimeMillis()
    ): String {
        val raw = buildUnifiedBackupJson(
            semesters, courses, classes, attendance, tasks, holidays, exams, syllabusTopics, exportedAtMs
        )
        return SettingsViewModel.compressQrPayload(raw)
    }

    private fun writeToSafFolder(
        context: Context,
        treeUriStr: String,
        fileName: String,
        content: String
    ) {
        try {
            val treeUri = Uri.parse(treeUriStr)
            val docId = DocumentsContract.getTreeDocumentId(treeUri)
            val parentDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)

            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, docId)
            var targetDocUri: Uri? = null
            context.contentResolver.query(
                childrenUri,
                arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                while (cursor.moveToNext()) {
                    if (cursor.getString(1) == fileName) {
                        targetDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, cursor.getString(0))
                        break
                    }
                }
            }

            val writeUri = targetDocUri ?: DocumentsContract.createDocument(
                context.contentResolver,
                parentDocUri,
                "application/octet-stream",
                fileName
            )
            if (writeUri != null) {
                context.contentResolver.openOutputStream(writeUri, "wt")?.use { out ->
                    out.write(content.toByteArray(Charsets.UTF_8))
                }
            }
        } catch (e: Exception) {
            android.util.Log.w("AutoBackupManager", "Could not mirror backup to SAF folder", e)
        }
    }
}
