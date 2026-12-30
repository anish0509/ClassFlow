package com.anish18.classflow.core.sync

import android.content.Context
import android.net.Uri
import androidx.core.net.toUri
import android.provider.DocumentsContract
import android.util.Log
import com.google.gson.Gson
import com.google.gson.JsonElement
import com.google.gson.JsonPrimitive
import com.anish18.classflow.core.data.model.Attendance
import com.anish18.classflow.core.data.model.ClassSession
import com.anish18.classflow.core.data.model.Course
import com.anish18.classflow.core.data.model.Exam
import com.anish18.classflow.core.data.model.Holiday
import com.anish18.classflow.core.data.model.Semester
import com.anish18.classflow.core.data.model.SyllabusTopic
import com.anish18.classflow.core.data.model.Task
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.math.BigDecimal
import java.security.MessageDigest
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Base64
import java.util.Locale
import java.util.UUID
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

object AutoBackupManager {

    private const val TAG = "AutoBackupManager"
    const val QR_PREFIX = "CF1:"
    const val MAX_DECOMPRESSED_BYTES = 16 * 1024 * 1024 // 16 MB
    private const val LOCAL_DIR = "auto_backups"
    private const val MAX_ROTATING_FILES = 3

    data class BackupWriteResult(
        val localFile: File?,
        val localError: String? = null,
        val safMirrored: Boolean? = null,
        val safError: String? = null
    )

    fun compressCf1OrThrow(rawJson: String): String {
        val byteOut = ByteArrayOutputStream()
        GZIPOutputStream(byteOut).use { gzip ->
            gzip.write(rawJson.toByteArray(Charsets.UTF_8))
        }
        val encoded = Base64.getUrlEncoder().encodeToString(byteOut.toByteArray())
        return QR_PREFIX + encoded
    }

    fun decompressCf1OrThrow(payload: String): String {
        val trimmed = payload.trim()
        require(trimmed.startsWith(QR_PREFIX)) { "Payload does not start with $QR_PREFIX prefix" }
        val base64Data = trimmed.removePrefix(QR_PREFIX).replace("\\s+".toRegex(), "")
        require(base64Data.isNotEmpty()) { "Empty CF1 payload" }
        val compressedBytes = Base64.getUrlDecoder().decode(base64Data)
        return GZIPInputStream(ByteArrayInputStream(compressedBytes)).use { gzip ->
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            var total = 0
            while (true) {
                val read = gzip.read(buffer)
                if (read <= 0) break
                total += read
                if (total > MAX_DECOMPRESSED_BYTES) {
                    throw IOException("Decompressed backup exceeds $MAX_DECOMPRESSED_BYTES byte limit")
                }
                out.write(buffer, 0, read)
            }
            out.toString(Charsets.UTF_8.name())
        }
    }

    /**
     * Compresses raw backup JSON into a CF1: gzip/base64url payload.
     * Throws on compression failure instead of emitting raw JSON labeled as CF1:.
     */
    fun compressQrPayload(rawJson: String): String = compressCf1OrThrow(rawJson)

    /**
     * Decompresses a CF1: payload up to [MAX_DECOMPRESSED_BYTES].
     * Returns empty string on invalid/corrupted/oversized CF1 payloads instead of returning raw "CF1:...".
     * Plain non-CF1 strings are returned trimmed for legacy JSON import compatibility.
     */
    fun decompressQrPayload(payload: String): String {
        val trimmed = payload.trim()
        if (!trimmed.startsWith(QR_PREFIX)) return trimmed
        return try {
            decompressCf1OrThrow(trimmed)
        } catch (e: Exception) {
            runCatching { Log.w(TAG, "Failed to decompress CF1 payload (${e.javaClass.simpleName})") }
            ""
        }
    }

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

    private fun escapeJsonString(s: String): String {
        val sb = StringBuilder(s.length)
        for (ch in s) {
            when (ch) {
                '\\' -> sb.append("\\\\")
                '"' -> sb.append("\\\"")
                '\b' -> sb.append("\\b")
                '\u000C' -> sb.append("\\f")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> {
                    if (ch.code in 0x00..0x1F) {
                        sb.append(String.format(Locale.ROOT, "\\u%04x", ch.code))
                    } else {
                        sb.append(ch)
                    }
                }
            }
        }
        return sb.toString()
    }

    private fun canonicalizeNumber(primitive: JsonPrimitive): String {
        return runCatching {
            val bd = primitive.asBigDecimal
            if (bd.compareTo(BigDecimal.ZERO) == 0) {
                "0"
            } else {
                val stripped = bd.stripTrailingZeros()
                if (stripped.scale() <= 0) {
                    stripped.toBigIntegerExact().toString()
                } else {
                    stripped.toPlainString()
                }
            }
        }.getOrElse { primitive.asString }
    }

    fun normalizedJsonString(element: JsonElement): String = when {
        element.isJsonObject -> {
            val obj = element.asJsonObject
            obj.keySet().sorted().joinToString(",", "{", "}") { key ->
                "\"${escapeJsonString(key)}\":${normalizedJsonString(obj.get(key))}"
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
                primitive.isString -> "\"${escapeJsonString(primitive.asString)}\""
                primitive.isBoolean -> primitive.asBoolean.toString()
                primitive.isNumber -> canonicalizeNumber(primitive)
                else -> primitive.toString()
            }
        }
        else -> "null"
    }

    /** Legacy unescaped canonicalization kept only for validating pre-fix Android backups on import. */
    internal fun legacyUnescapedNormalizedJsonString(element: JsonElement): String = when {
        element.isJsonObject -> {
            val obj = element.asJsonObject
            obj.keySet().sorted().joinToString(",", "{", "}") { key ->
                "\"$key\":${legacyUnescapedNormalizedJsonString(obj.get(key))}"
            }
        }
        element.isJsonArray -> {
            val arr = element.asJsonArray
            (0 until arr.size()).joinToString(",", "[", "]") { idx ->
                legacyUnescapedNormalizedJsonString(arr.get(idx))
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
        val digest = MessageDigest.getInstance("SHA-256")
        return digest.digest(content.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(Locale.ROOT, it) }
    }

    private fun writeTextAtomically(target: File, text: String) {
        val parent = target.parentFile ?: throw IOException("Target file has no parent directory: ${target.name}")
        val temp = File(parent, "${target.name}.${System.nanoTime()}.${UUID.randomUUID().toString().take(6)}.tmp")
        var renamed = false
        try {
            FileOutputStream(temp).use { out ->
                out.write(text.toByteArray(Charsets.UTF_8))
                out.flush()
                out.fd.sync()
            }
            if (!temp.renameTo(target)) {
                throw IOException("Atomic rename failed for ${target.name}")
            }
            renamed = true
        } finally {
            if (!renamed && temp.exists()) {
                runCatching { temp.delete() }
            }
        }
    }

    fun writeBackupSnapshotWithResult(
        context: Context,
        compressedCf1Payload: String,
        folderTreeUriStr: String?
    ): BackupWriteResult {
        val latestFile = try {
            val dir = File(context.filesDir, LOCAL_DIR).apply { mkdirs() }
            val stamp = LocalDateTime.now()
                .format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss_SSS", Locale.ROOT))
            val suffix = UUID.randomUUID().toString().take(6)
            val latest = File(dir, "classflow_latest.cf1")
            writeTextAtomically(latest, compressedCf1Payload)

            val datedFile = File(dir, "classflow_backup_${stamp}_$suffix.cf1")
            writeTextAtomically(datedFile, compressedCf1Payload)

            val datedFiles = dir.listFiles { f ->
                f.isFile && f.name.startsWith("classflow_backup_") && f.name.endsWith(".cf1")
            }?.sortedByDescending { it.lastModified() }.orEmpty()
            datedFiles.drop(MAX_ROTATING_FILES).forEach { runCatching { it.delete() } }
            latest
        } catch (e: Exception) {
            Log.e(TAG, "Failed writing local auto-backup", e)
            return BackupWriteResult(localFile = null, localError = e.message ?: "Local backup write failed")
        }

        if (folderTreeUriStr.isNullOrBlank()) {
            return BackupWriteResult(localFile = latestFile, safMirrored = null)
        }

        return try {
            val mirrored = writeToSafFolder(context, folderTreeUriStr, "classflow_auto_latest.cf1", compressedCf1Payload)
            if (mirrored) {
                BackupWriteResult(localFile = latestFile, safMirrored = true)
            } else {
                Log.e(TAG, "Mirroring .cf1 snapshot to SAF folder failed")
                BackupWriteResult(localFile = latestFile, safMirrored = false, safError = "SAF mirror failed")
            }
        } catch (e: Exception) {
            Log.w(TAG, "Could not mirror backup to SAF folder", e)
            BackupWriteResult(localFile = latestFile, safMirrored = false, safError = e.message ?: "SAF mirror failed")
        }
    }

    fun writeBackupSnapshot(
        context: Context,
        compressedCf1Payload: String,
        folderTreeUriStr: String?
    ): File? {
        val result = writeBackupSnapshotWithResult(context, compressedCf1Payload, folderTreeUriStr)
        return if (result.localFile != null && result.safMirrored != false) result.localFile else null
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
        return compressCf1OrThrow(raw)
    }

    /**
     * Writes to a sibling temp document in the SAF folder first and swaps it into place so
     * an interrupted write never truncates the previous valid backup with `"wt"`.
     */
    private fun writeToSafFolder(
        context: Context,
        treeUriStr: String,
        fileName: String,
        content: String
    ): Boolean {
        val resolver = context.contentResolver
        val treeUri = treeUriStr.toUri()
        val docId = DocumentsContract.getTreeDocumentId(treeUri)
        val parentDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, docId)

        var existingDocUri: Uri? = null
        var prevDocUri: Uri? = null
        val prevName = "$fileName.prev"
        resolver.query(
            childrenUri,
            arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME),
            null,
            null,
            null
        )?.use { cursor ->
            while (cursor.moveToNext()) {
                val id = cursor.getString(0)
                val name = cursor.getString(1)
                when (name) {
                    fileName -> existingDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, id)
                    prevName -> prevDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, id)
                }
            }
        }

        val tempName = "$fileName.${System.currentTimeMillis()}.${UUID.randomUUID().toString().take(6)}.tmp"
        val tempDocUri = DocumentsContract.createDocument(
            resolver,
            parentDocUri,
            "application/octet-stream",
            tempName
        ) ?: return false

        try {
            val stream = resolver.openOutputStream(tempDocUri, "w")
                ?: throw IOException("Unable to open SAF temp document output stream")
            stream.use { out ->
                out.write(content.toByteArray(Charsets.UTF_8))
                out.flush()
            }

            val existingUri = existingDocUri
            if (existingUri == null) {
                val renamed = DocumentsContract.renameDocument(resolver, tempDocUri, fileName)
                return renamed != null
            }

            // Preserve the old valid snapshot until the new file is safely in place
            prevDocUri?.let { runCatching { DocumentsContract.deleteDocument(resolver, it) } }
            val rotatedOld = runCatching {
                DocumentsContract.renameDocument(resolver, existingUri, prevName)
            }.getOrNull()
            if (rotatedOld == null) {
                // Provider refused renaming existing file; abort without deleting or truncating it
                runCatching { DocumentsContract.deleteDocument(resolver, tempDocUri) }
                return false
            }

            val promoted = runCatching {
                DocumentsContract.renameDocument(resolver, tempDocUri, fileName)
            }.getOrNull()
            if (promoted == null) {
                // Roll back the rotated old snapshot
                runCatching { DocumentsContract.renameDocument(resolver, rotatedOld, fileName) }
                runCatching { DocumentsContract.deleteDocument(resolver, tempDocUri) }
                return false
            }

            runCatching { DocumentsContract.deleteDocument(resolver, rotatedOld) }
            return true
        } catch (e: Exception) {
            runCatching { DocumentsContract.deleteDocument(resolver, tempDocUri) }
            throw e
        }
    }
}
