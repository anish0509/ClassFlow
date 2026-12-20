package com.anish18.classflow.core.data.util

import android.content.Context
import android.net.Uri
import android.webkit.MimeTypeMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.Locale
import java.util.UUID

/**
 * Safe file storage utilities for course attachments.
 * Enforces strict course-id validation, filename sanitization, canonical root containment,
 * size caps, atomic temp-file writes, and IO-dispatcher execution.
 */
object AttachmentStorage {

    const val ATTACHMENTS_ROOT_DIR = "attachments"
    const val MAX_ATTACHMENT_BYTES: Long = 25L * 1024L * 1024L // 25 MB
    private const val MAX_FILE_NAME_LENGTH = 120
    private val SAFE_COURSE_ID_REGEX = Regex("^[A-Za-z0-9_-]{1,128}$")
    private val DISALLOWED_NAME_CHARS = Regex("[^A-Za-z0-9._-]")
    private val MULTI_DOTS = Regex("\\.{2,}")

    data class StoredAttachment(
        val fileName: String,
        val localPath: String,
        val mimeType: String,
        val fileType: String,
        val sizeBytes: Long
    )

    fun isValidCourseId(courseId: String): Boolean =
        SAFE_COURSE_ID_REGEX.matches(courseId)

    fun sanitizeFileName(raw: String, fallback: String = "attachment"): String {
        val strippedNulls = raw.replace("\u0000", "")
        // Handle both POSIX and Windows separators before taking basename
        val base = strippedNulls
            .substringAfterLast('/')
            .substringAfterLast('\\')
            .let { File(it).name }
            .trim()
        if (base.isEmpty() || base == "." || base == "..") return fallback

        val cleaned = base
            .replace(DISALLOWED_NAME_CHARS, "_")
            .replace(MULTI_DOTS, ".")
            .trim('.', '_', ' ')
        if (cleaned.isEmpty() || cleaned == "." || cleaned == "..") return fallback

        if (cleaned.length <= MAX_FILE_NAME_LENGTH) return cleaned
        val extIdx = cleaned.lastIndexOf('.')
        return if (extIdx > 0 && cleaned.length - extIdx <= 16) {
            val ext = cleaned.substring(extIdx)
            val stemMax = (MAX_FILE_NAME_LENGTH - ext.length).coerceAtLeast(1)
            cleaned.substring(0, stemMax).trimEnd('.', '_') + ext
        } else {
            cleaned.take(MAX_FILE_NAME_LENGTH)
        }
    }

    fun resolveRootDir(context: Context): File =
        File(context.filesDir, ATTACHMENTS_ROOT_DIR)

    fun resolveCourseDir(rootDir: File, courseId: String): File? {
        if (!isValidCourseId(courseId)) return null
        return runCatching {
            val canonicalRoot = rootDir.canonicalFile.toPath()
            val candidate = File(rootDir, courseId).canonicalFile.toPath()
            if (candidate != canonicalRoot && candidate.startsWith(canonicalRoot)) {
                candidate.toFile()
            } else {
                null
            }
        }.getOrNull()
    }

    fun resolveCourseDir(context: Context, courseId: String): File? =
        resolveCourseDir(resolveRootDir(context), courseId)

    fun resolveAttachmentFile(rootDir: File, courseId: String, untrustedFileName: String): File? {
        val courseDir = resolveCourseDir(rootDir, courseId) ?: return null
        val safeName = sanitizeFileName(untrustedFileName)
        return runCatching {
            val canonicalCourse = courseDir.canonicalFile.toPath()
            val candidate = File(courseDir, safeName).canonicalFile.toPath()
            if (candidate != canonicalCourse && candidate.startsWith(canonicalCourse)) {
                candidate.toFile()
            } else {
                null
            }
        }.getOrNull()
    }

    fun isPathWithinAttachmentsRoot(rootDir: File, candidatePath: String): Boolean {
        if (candidatePath.isBlank() || candidatePath.contains('\u0000')) return false
        return runCatching {
            val canonicalRoot = rootDir.canonicalFile.toPath()
            val candidate = File(candidatePath).canonicalFile.toPath()
            candidate != canonicalRoot && candidate.startsWith(canonicalRoot)
        }.getOrDefault(false)
    }

    fun detectMimeType(fileName: String, resolverMimeType: String? = null): String {
        val cleanResolver = resolverMimeType?.trim()?.takeIf { it.isNotEmpty() }
        if (cleanResolver != null && cleanResolver != "application/octet-stream") {
            return cleanResolver
        }
        val ext = fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)
        if (ext.isEmpty()) return "application/octet-stream"
        val mapMime = runCatching {
            MimeTypeMap.getSingleton()?.getMimeTypeFromExtension(ext)
        }.getOrNull()
        if (!mapMime.isNullOrBlank()) return mapMime
        return when (ext) {
            "pdf" -> "application/pdf"
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "webp" -> "image/webp"
            "gif" -> "image/gif"
            "heic" -> "image/heic"
            "txt" -> "text/plain"
            "csv" -> "text/csv"
            "doc" -> "application/msword"
            "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
            "ppt" -> "application/vnd.ms-powerpoint"
            "pptx" -> "application/vnd.openxmlformats-officedocument.presentationml.presentation"
            "xls" -> "application/vnd.ms-excel"
            "xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
            else -> "application/octet-stream"
        }
    }

    fun classifyFileType(fileName: String, mimeType: String? = null): String {
        val mime = detectMimeType(fileName, mimeType).lowercase(Locale.ROOT)
        return when {
            mime == "application/pdf" || fileName.endsWith(".pdf", ignoreCase = true) -> "pdf"
            mime.startsWith("image/") -> "image"
            else -> "other"
        }
    }

    suspend fun copyUriToCourseStorage(
        context: Context,
        courseId: String,
        sourceUri: Uri,
        untrustedFileName: String,
        maxBytes: Long = MAX_ATTACHMENT_BYTES
    ): Result<StoredAttachment> = withContext(Dispatchers.IO) {
        val courseDir = resolveCourseDir(context, courseId)
            ?: return@withContext Result.failure(IllegalArgumentException("Invalid course ID"))
        if (!courseDir.exists() && !courseDir.mkdirs()) {
            return@withContext Result.failure(IOException("Unable to create attachment directory"))
        }

        val resolverMime = runCatching { context.contentResolver.getType(sourceUri) }.getOrNull()
        val safeName = sanitizeFileName(untrustedFileName)
        val mimeType = detectMimeType(safeName, resolverMime)
        val fileType = classifyFileType(safeName, mimeType)

        val uniqueName = "${UUID.randomUUID().toString().take(8)}_$safeName"
        val targetFile = resolveAttachmentFile(resolveRootDir(context), courseId, uniqueName)
            ?: return@withContext Result.failure(IllegalArgumentException("Invalid attachment path"))
        val tempFile = File(courseDir, ".${targetFile.name}.${System.nanoTime()}.tmp")

        val input = try {
            context.contentResolver.openInputStream(sourceUri)
        } catch (e: Exception) {
            return@withContext Result.failure(e)
        } ?: return@withContext Result.failure(IOException("Unable to open selected file"))

        var totalBytes = 0L
        var moved = false
        try {
            input.use { stream ->
                FileOutputStream(tempFile).use { out ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = stream.read(buffer)
                        if (read <= 0) break
                        totalBytes += read
                        if (totalBytes > maxBytes) {
                            throw IOException("Attachment exceeds maximum allowed size (${maxBytes / (1024 * 1024)} MB)")
                        }
                        out.write(buffer, 0, read)
                    }
                    out.flush()
                    out.fd.sync()
                }
            }
            if (!tempFile.renameTo(targetFile)) {
                throw IOException("Failed to finalize attachment file")
            }
            moved = true
            Result.success(
                StoredAttachment(
                    fileName = safeName,
                    localPath = targetFile.absolutePath,
                    mimeType = mimeType,
                    fileType = fileType,
                    sizeBytes = totalBytes
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            if (!moved && tempFile.exists()) {
                runCatching { tempFile.delete() }
            }
        }
    }

    suspend fun deleteAttachmentFile(context: Context, localPath: String): Boolean =
        withContext(Dispatchers.IO) {
            val root = resolveRootDir(context)
            if (!isPathWithinAttachmentsRoot(root, localPath)) return@withContext false
            runCatching {
                val target = File(localPath).canonicalFile
                target.exists() && target.delete()
            }.getOrDefault(false)
        }

    suspend fun deleteCourseAttachmentsDir(context: Context, courseId: String): Boolean =
        withContext(Dispatchers.IO) {
            val courseDir = resolveCourseDir(context, courseId) ?: return@withContext false
            runCatching {
                courseDir.exists() && courseDir.deleteRecursively()
            }.getOrDefault(false)
        }
}
