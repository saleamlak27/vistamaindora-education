package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

data class ChatAttachment(
    val fileName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val base64: String
)

object ChatAttachmentHelper {
    const val MAX_RAW_ATTACHMENT_BYTES = 340 * 1024 // ~453 KB base64, safely < 620 KB rule cap
    private val ALLOWED_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp", "pdf", "txt", "zip")

    suspend fun readAndValidateAttachment(context: Context, uri: Uri): Result<ChatAttachment> =
        withContext(Dispatchers.IO) {
            try {
                val resolver = context.contentResolver
                val rawMime = resolver.getType(uri)?.ifBlank { null } ?: "application/octet-stream"
                val rawName = queryDisplayName(context, uri) ?: "attachment"
                val safeName = rawName.substringAfterLast('/')
                    .substringAfterLast('\\')
                    .replace(Regex("[^a-zA-Z0-9._\\-]"), "_")
                    .take(120)
                    .ifBlank { "attachment" }
                val ext = safeName.substringAfterLast('.', "").lowercase()

                if (rawMime.startsWith("image/", ignoreCase = true)) {
                    val bitmap = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
                        ?: return@withContext Result.failure(IllegalArgumentException("Could not decode image."))
                    val maxDim = 960
                    val scale = minOf(1f, maxDim.toFloat() / maxOf(bitmap.width, bitmap.height).toFloat())
                    val target = if (scale < 1f) {
                        Bitmap.createScaledBitmap(
                            bitmap,
                            maxOf(1, (bitmap.width * scale).toInt()),
                            maxOf(1, (bitmap.height * scale).toInt()),
                            true
                        )
                    } else bitmap

                    var quality = 78
                    var bytes: ByteArray
                    do {
                        val out = ByteArrayOutputStream()
                        target.compress(Bitmap.CompressFormat.JPEG, quality, out)
                        bytes = out.toByteArray()
                        quality -= 12
                    } while (bytes.size > MAX_RAW_ATTACHMENT_BYTES && quality >= 30)

                    if (target !== bitmap) target.recycle()
                    bitmap.recycle()

                    if (bytes.size > MAX_RAW_ATTACHMENT_BYTES) {
                        return@withContext Result.failure(IllegalArgumentException("Image is too large even after compression."))
                    }
                    val base64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
                    val jpgName = safeName.substringBeforeLast('.').ifBlank { "image" } + ".jpg"
                    return@withContext Result.success(
                        ChatAttachment(
                            fileName = jpgName.take(120),
                            mimeType = "image/jpeg",
                            sizeBytes = bytes.size.toLong(),
                            base64 = base64
                        )
                    )
                }

                if (ext !in ALLOWED_EXTENSIONS) {
                    return@withContext Result.failure(
                        IllegalArgumentException("Unsupported file type. Allowed: JPG, PNG, WEBP, PDF, TXT, ZIP.")
                    )
                }

                val bytes = resolver.openInputStream(uri)?.use { input ->
                    val out = ByteArrayOutputStream()
                    val buf = ByteArray(8192)
                    var total = 0L
                    while (true) {
                        val read = input.read(buf)
                        if (read <= 0) break
                        total += read
                        if (total > MAX_RAW_ATTACHMENT_BYTES) {
                            return@withContext Result.failure(
                                IllegalArgumentException("Chat files must be under 340 KB. Share larger files via course resources.")
                            )
                        }
                        out.write(buf, 0, read)
                    }
                    out.toByteArray()
                } ?: return@withContext Result.failure(IllegalStateException("Could not open selected file."))

                if (bytes.isEmpty()) {
                    return@withContext Result.failure(IllegalArgumentException("Selected file is empty."))
                }

                val resolvedMime = when (ext) {
                    "pdf" -> "application/pdf"
                    "zip" -> "application/zip"
                    "txt" -> "text/plain"
                    else -> rawMime
                }

                Result.success(
                    ChatAttachment(
                        fileName = safeName,
                        mimeType = resolvedMime.take(120),
                        sizeBytes = bytes.size.toLong(),
                        base64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
                    )
                )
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
                } else null
            }
    }
}
