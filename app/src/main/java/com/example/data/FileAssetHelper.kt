package com.example.data

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.util.Base64
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream

data class SelectedCourseAsset(
    val fileName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val chunksBase64: List<String>
)

data class SavedFileResult(
    val internalFile: File,
    val displayLocation: String,
    val mimeType: String
)

object FileAssetHelper {

    suspend fun readAssetChunks(context: Context, uri: Uri): Result<SelectedCourseAsset> =
        withContext(Dispatchers.IO) {
            try {
                val resolver = context.contentResolver
                val mimeType = resolver.getType(uri)?.ifBlank { null } ?: inferMimeType(uri.toString())
                val rawName = queryDisplayName(context, uri) ?: "course_material.${if (mimeType.contains("zip")) "zip" else "pdf"}"
                val safeName = sanitizeFileName(rawName)

                val allowed = mimeType.contains("pdf", ignoreCase = true) ||
                    mimeType.contains("zip", ignoreCase = true) ||
                    safeName.endsWith(".pdf", ignoreCase = true) ||
                    safeName.endsWith(".zip", ignoreCase = true)

                if (!allowed) {
                    return@withContext Result.failure(
                        IllegalArgumentException("Please select a PDF or ZIP file from your device.")
                    )
                }

                val resolvedMime = when {
                    safeName.endsWith(".zip", ignoreCase = true) || mimeType.contains("zip", ignoreCase = true) ->
                        "application/zip"
                    else -> "application/pdf"
                }

                val bytes = resolver.openInputStream(uri)?.use { input ->
                    val out = ByteArrayOutputStream()
                    val buf = ByteArray(16 * 1024)
                    var total = 0L
                    while (true) {
                        val read = input.read(buf)
                        if (read <= 0) break
                        total += read
                        if (total > AppConfig.MAX_ASSET_BYTES) {
                            return@withContext Result.failure(
                                IllegalArgumentException("File exceeds the 10 MB upload limit. Compress the PDF/ZIP and try again.")
                            )
                        }
                        out.write(buf, 0, read)
                    }
                    out.toByteArray()
                } ?: return@withContext Result.failure(IllegalStateException("Could not open selected file."))

                if (bytes.isEmpty()) {
                    return@withContext Result.failure(IllegalArgumentException("Selected file is empty."))
                }

                val chunks = mutableListOf<String>()
                var offset = 0
                while (offset < bytes.size) {
                    val end = minOf(offset + AppConfig.CHUNK_RAW_BYTES, bytes.size)
                    val slice = bytes.copyOfRange(offset, end)
                    chunks.add(Base64.encodeToString(slice, Base64.NO_WRAP))
                    offset = end
                }

                Result.success(
                    SelectedCourseAsset(
                        fileName = safeName,
                        mimeType = resolvedMime,
                        sizeBytes = bytes.size.toLong(),
                        chunksBase64 = chunks
                    )
                )
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun compressCoverImageToBase64(context: Context, uri: Uri): Result<String> =
        withContext(Dispatchers.IO) {
            try {
                val original = context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream)
                } ?: return@withContext Result.failure(IllegalStateException("Unable to read selected image."))

                val maxSide = 720
                val ratio = minOf(1f, maxSide.toFloat() / maxOf(original.width, original.height).toFloat())
                val targetW = maxOf(1, (original.width * ratio).toInt())
                val targetH = maxOf(1, (original.height * ratio).toInt())
                val scaled = if (ratio < 1f) {
                    Bitmap.createScaledBitmap(original, targetW, targetH, true)
                } else {
                    original
                }

                var quality = 78
                var encoded: String
                do {
                    val out = ByteArrayOutputStream()
                    scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
                    encoded = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
                    quality -= 10
                } while (encoded.length > AppConfig.MAX_COVER_BASE64_LEN && quality >= 28)

                if (scaled !== original) scaled.recycle()
                original.recycle()

                if (encoded.length > AppConfig.MAX_COVER_BASE64_LEN) {
                    return@withContext Result.failure(IllegalArgumentException("Cover image is too large even after compression."))
                }
                Result.success(encoded)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    fun decodeBase64Bitmap(base64: String): Bitmap? {
        if (base64.isBlank()) return null
        return try {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } catch (_: Exception) {
            null
        }
    }

    suspend fun saveCourseBytesToDevice(
        context: Context,
        courseId: String,
        fileName: String,
        mimeType: String,
        chunksBase64: List<String>
    ): Result<SavedFileResult> = withContext(Dispatchers.IO) {
        try {
            val safeCourseId = courseId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
            val safeName = sanitizeFileName(fileName)
            val cacheDir = File(context.filesDir, "courses").apply { mkdirs() }
            val internalFile = File(cacheDir, "${safeCourseId}_$safeName")

            // Decode chunks sequentially to keep memory usage low
            FileOutputStream(internalFile).use { fos ->
                chunksBase64.forEach { chunk ->
                    val decoded = Base64.decode(chunk, Base64.DEFAULT)
                    fos.write(decoded)
                }
                fos.flush()
            }

            // Export copy to public Downloads/JavaGoat/ (zero-permission MediaStore on API 29+)
            val displayLocation = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, safeName)
                    put(MediaStore.Downloads.MIME_TYPE, mimeType)
                    put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/VistaMindoraEducation")
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                if (uri != null) {
                    resolver.openOutputStream(uri)?.use { out ->
                        internalFile.inputStream().use { input -> input.copyTo(out) }
                    }
                    values.clear()
                    values.put(MediaStore.Downloads.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                    "Downloads/VistaMindoraEducation/$safeName"
                } else {
                    internalFile.absolutePath
                }
            } else {
                val extDir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
                    ?.let { File(it, "VistaMindoraEducation").apply { mkdirs() } }
                if (extDir != null) {
                    val dest = File(extDir, safeName)
                    internalFile.copyTo(dest, overwrite = true)
                    "Download/VistaMindoraEducation/$safeName"
                } else {
                    internalFile.absolutePath
                }
            }

            Result.success(
                SavedFileResult(
                    internalFile = internalFile,
                    displayLocation = displayLocation,
                    mimeType = mimeType
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun getLocalCourseFile(context: Context, courseId: String, fileName: String): File? {
        val safeCourseId = courseId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        val safeName = sanitizeFileName(fileName)
        val file = File(File(context.filesDir, "courses"), "${safeCourseId}_$safeName")
        return if (file.exists() && file.length() > 0L) file else null
    }

    fun openCourseFile(context: Context, file: File, mimeType: String): Result<Unit> {
        return try {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mimeType.ifBlank { inferMimeType(file.name) })
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(intent, "Open course material"))
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? {
        return context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else {
                    null
                }
            }
    }

    private fun sanitizeFileName(raw: String): String {
        val cleaned = raw.substringAfterLast('/')
            .substringAfterLast('\\')
            .replace(Regex("[^a-zA-Z0-9._\\-]"), "_")
            .take(120)
        return cleaned.ifBlank { "course_material.pdf" }
    }

    private fun inferMimeType(name: String): String =
        if (name.endsWith(".zip", ignoreCase = true)) "application/zip" else "application/pdf"

    fun formatFileSize(bytes: Long): String {
        if (bytes < 1024L) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return String.format("%.1f KB", kb)
        val mb = kb / 1024.0
        return String.format("%.2f MB", mb)
    }
}
