package com.tapocdev.packpulse.data.storage

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class CameraCaptureTarget(
    val file: File,
    val contentUri: Uri
)

data class ImportedMedicalFile(
    val localPath: String,
    val displayName: String,
    val mimeType: String,
    val originalUriString: String
)

object DogMediaStorage {
    private const val AVATAR_DIR = "dog_avatars"
    private const val GROWTH_PHOTOS_DIR = "growth_photos"
    private const val SYMPTOM_MEDIA_DIR = "symptom_media"
    private const val PRESCRIPTIONS_DIR = "prescriptions"
    private const val MEDICAL_RECORDS_DIR = "medical_records"
    private const val VET_EXPORTS_DIR = "vet_exports"
    private const val CAMERA_CACHE_DIR = "camera_captures"
    private const val MAX_AVATAR_DIMENSION_PX = 512

    fun fileProviderAuthority(context: Context): String = "${context.packageName}.fileprovider"

    fun createCameraPhotoTarget(
        context: Context,
        prefix: String = "photo"
    ): CameraCaptureTarget {
        val cacheDir = File(context.cacheDir, CAMERA_CACHE_DIR).apply { mkdirs() }
        val file = File(cacheDir, "${prefix}_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(context, fileProviderAuthority(context), file)
        return CameraCaptureTarget(file = file, contentUri = uri)
    }

    fun createCameraVideoTarget(
        context: Context,
        prefix: String = "video"
    ): CameraCaptureTarget {
        val cacheDir = File(context.cacheDir, CAMERA_CACHE_DIR).apply { mkdirs() }
        val file = File(cacheDir, "${prefix}_${System.currentTimeMillis()}.mp4")
        val uri = FileProvider.getUriForFile(context, fileProviderAuthority(context), file)
        return CameraCaptureTarget(file = file, contentUri = uri)
    }

    fun createOpenCameraPhotoIntent(target: CameraCaptureTarget): Intent {
        return Intent(MediaStore.ACTION_IMAGE_CAPTURE).apply {
            putExtra(MediaStore.EXTRA_OUTPUT, target.contentUri)
            addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    fun createOpenCameraVideoIntent(target: CameraCaptureTarget): Intent {
        return Intent(MediaStore.ACTION_VIDEO_CAPTURE).apply {
            putExtra(MediaStore.EXTRA_OUTPUT, target.contentUri)
            addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    suspend fun saveDogAvatarFromUri(
        context: Context,
        dogId: Long,
        sourceUri: Uri
    ): String? = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val decoded = decodeDownsampledBitmap(resolver, sourceUri, MAX_AVATAR_DIMENSION_PX)
            ?: return@withContext null
        saveAvatarBitmap(context, dogId, decoded)
    }

    suspend fun saveDogAvatarFromFile(
        context: Context,
        dogId: Long,
        sourceFile: File,
        deleteSourceAfterCopy: Boolean = true
    ): String? = withContext(Dispatchers.IO) {
        if (!sourceFile.exists() || sourceFile.length() <= 0L) return@withContext null
        val decoded = decodeDownsampledBitmap(sourceFile, MAX_AVATAR_DIMENSION_PX)
            ?: return@withContext null
        val savedPath = saveAvatarBitmap(context, dogId, decoded)
        if (deleteSourceAfterCopy) {
            sourceFile.delete()
        }
        savedPath
    }

    suspend fun saveGrowthPhotoFromUri(
        context: Context,
        dogId: Long,
        sourceUri: Uri
    ): String? = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val growthDir = File(context.filesDir, GROWTH_PHOTOS_DIR).apply { mkdirs() }
        val destination = File(growthDir, "growth_${dogId}_${System.currentTimeMillis()}.jpg")

        try {
            resolver.openInputStream(sourceUri)?.use { input ->
                FileOutputStream(destination).use { output ->
                    input.copyTo(output)
                }
            } ?: return@withContext null
            destination.absolutePath
        } catch (_: Exception) {
            destination.delete()
            null
        }
    }

    fun growthPhotosDirectory(context: Context): File =
        File(context.filesDir, GROWTH_PHOTOS_DIR).apply { mkdirs() }

    fun createTempGrowthCaptureFile(
        context: Context,
        dogId: Long
    ): File {
        val cacheDir = File(context.cacheDir, CAMERA_CACHE_DIR).apply { mkdirs() }
        return File(cacheDir, "growth_capture_${dogId}_${System.currentTimeMillis()}.jpg")
    }

    suspend fun saveGrowthPhotoFromFile(
        context: Context,
        dogId: Long,
        sourceFile: File,
        deleteSourceAfterCopy: Boolean = true
    ): String? = withContext(Dispatchers.IO) {
        copyFileToAppDir(
            context = context,
            dirName = GROWTH_PHOTOS_DIR,
            fileName = "growth_${dogId}_${System.currentTimeMillis()}.jpg",
            sourceFile = sourceFile,
            deleteSourceAfterCopy = deleteSourceAfterCopy
        )
    }

    fun decodeOrientedBitmap(
        path: String,
        maxDimensionPx: Int = 1024
    ): Bitmap? {
        val file = File(path)
        if (!file.exists() || !file.isFile) return null
        val decoded = decodeDownsampledBitmap(file, maxDimensionPx) ?: return null
        val orientation = runCatching {
            ExifInterface(file.absolutePath).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.preScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.preScale(-1f, 1f)
            }
            else -> return decoded
        }

        return try {
            val rotated = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
            if (rotated != decoded) {
                decoded.recycle()
            }
            rotated
        } catch (_: Exception) {
            decoded
        }
    }

    suspend fun saveSymptomMediaFromUri(
        context: Context,
        dogId: Long,
        sourceUri: Uri
    ): String? = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val mimeType = resolver.getType(sourceUri).orEmpty()
        val extension = when {
            mimeType.startsWith("video/") -> "mp4"
            mimeType.contains("png", ignoreCase = true) -> "png"
            mimeType.contains("webp", ignoreCase = true) -> "webp"
            else -> "jpg"
        }
        val mediaDir = File(context.filesDir, SYMPTOM_MEDIA_DIR).apply { mkdirs() }
        val destination = File(mediaDir, "symptom_${dogId}_${System.currentTimeMillis()}.$extension")

        try {
            resolver.openInputStream(sourceUri)?.use { input ->
                FileOutputStream(destination).use { output ->
                    input.copyTo(output)
                }
            } ?: return@withContext null
            destination.absolutePath
        } catch (_: Exception) {
            destination.delete()
            null
        }
    }

    suspend fun saveSymptomMediaFromFile(
        context: Context,
        dogId: Long,
        sourceFile: File,
        isVideo: Boolean,
        deleteSourceAfterCopy: Boolean = true
    ): String? = withContext(Dispatchers.IO) {
        val extension = if (isVideo) "mp4" else "jpg"
        copyFileToAppDir(
            context = context,
            dirName = SYMPTOM_MEDIA_DIR,
            fileName = "symptom_${dogId}_${System.currentTimeMillis()}.$extension",
            sourceFile = sourceFile,
            deleteSourceAfterCopy = deleteSourceAfterCopy
        )
    }

    suspend fun savePrescriptionPhotoFromUri(
        context: Context,
        dogId: Long,
        sourceUri: Uri
    ): String? = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val rxDir = File(context.filesDir, PRESCRIPTIONS_DIR).apply { mkdirs() }
        val destination = File(rxDir, "rx_${dogId}_${System.currentTimeMillis()}.jpg")

        try {
            resolver.openInputStream(sourceUri)?.use { input ->
                FileOutputStream(destination).use { output ->
                    input.copyTo(output)
                }
            } ?: return@withContext null
            destination.absolutePath
        } catch (_: Exception) {
            destination.delete()
            null
        }
    }

    suspend fun savePrescriptionPhotoFromFile(
        context: Context,
        dogId: Long,
        sourceFile: File,
        deleteSourceAfterCopy: Boolean = true
    ): String? = withContext(Dispatchers.IO) {
        copyFileToAppDir(
            context = context,
            dirName = PRESCRIPTIONS_DIR,
            fileName = "rx_${dogId}_${System.currentTimeMillis()}.jpg",
            sourceFile = sourceFile,
            deleteSourceAfterCopy = deleteSourceAfterCopy
        )
    }

    fun isVideoPath(path: String): Boolean {
        val lower = path.lowercase()
        return lower.endsWith(".mp4") || lower.endsWith(".mov") || lower.endsWith(".mkv") || lower.endsWith(".webm")
    }

    fun isImagePathOrMime(path: String, mimeType: String = ""): Boolean {
        val lowerMime = mimeType.lowercase()
        if (lowerMime.startsWith("image/")) return true
        val lowerPath = path.lowercase()
        return lowerPath.endsWith(".jpg") ||
            lowerPath.endsWith(".jpeg") ||
            lowerPath.endsWith(".png") ||
            lowerPath.endsWith(".webp") ||
            lowerPath.endsWith(".bmp") ||
            lowerPath.endsWith(".heic")
    }

    fun isPdfPathOrMime(path: String, mimeType: String = ""): Boolean {
        return mimeType.equals("application/pdf", ignoreCase = true) ||
            path.lowercase().endsWith(".pdf")
    }

    fun medicalRecordsDirectory(context: Context): File =
        File(context.filesDir, MEDICAL_RECORDS_DIR).apply { mkdirs() }

    fun vetExportsDirectory(context: Context): File =
        File(context.filesDir, VET_EXPORTS_DIR).apply { mkdirs() }

    fun getShareableUri(context: Context, file: File): Uri =
        FileProvider.getUriForFile(context, fileProviderAuthority(context), file)

    fun createVetSummaryExportFile(
        context: Context,
        dogName: String,
        timestampEpochMs: Long = System.currentTimeMillis()
    ): File {
        val dir = vetExportsDirectory(context)
        val safeDog = dogName
            .trim()
            .replace(Regex("[^A-Za-z0-9]+"), "_")
            .trim('_')
            .ifBlank { "Dog" }
            .take(28)
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date(timestampEpochMs))
        return File(dir, "PackPulse_VetSummary_${safeDog}_$stamp.pdf")
    }

    suspend fun saveMedicalDocumentFromUri(
        context: Context,
        dogId: Long,
        sourceUri: Uri
    ): ImportedMedicalFile? = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val rawDisplayName = queryDisplayName(resolver, sourceUri)
            ?: sourceUri.lastPathSegment?.substringAfterLast('/')
            ?: "medical_record"
        val mimeType = resolver.getType(sourceUri)
            ?: inferMimeTypeFromFileName(rawDisplayName)

        val extension = inferExtension(rawDisplayName, mimeType)
        val safeBase = rawDisplayName
            .substringBeforeLast('.', rawDisplayName)
            .replace(Regex("[^A-Za-z0-9._-]+"), "_")
            .trim('_')
            .ifBlank { "vet_clinic_record" }
            .take(40)

        val dir = medicalRecordsDirectory(context)
        val destination = File(dir, "med_${dogId}_${System.currentTimeMillis()}_${safeBase}.$extension")

        try {
            resolver.openInputStream(sourceUri)?.use { input ->
                FileOutputStream(destination).use { output ->
                    input.copyTo(output)
                }
            } ?: return@withContext null

            if (destination.length() <= 0L) {
                destination.delete()
                return@withContext null
            }

            ImportedMedicalFile(
                localPath = destination.absolutePath,
                displayName = rawDisplayName,
                mimeType = mimeType,
                originalUriString = sourceUri.toString()
            )
        } catch (_: Exception) {
            destination.delete()
            null
        }
    }

    suspend fun saveXrayImageFromUri(
        context: Context,
        dogId: Long,
        sourceUri: Uri
    ): String? = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val mimeType = resolver.getType(sourceUri).orEmpty()
        val ext = when {
            mimeType.contains("png", ignoreCase = true) -> "png"
            mimeType.contains("webp", ignoreCase = true) -> "webp"
            else -> "jpg"
        }
        val dir = medicalRecordsDirectory(context)
        val destination = File(dir, "xray_${dogId}_${System.currentTimeMillis()}.$ext")
        try {
            resolver.openInputStream(sourceUri)?.use { input ->
                FileOutputStream(destination).use { output ->
                    input.copyTo(output)
                }
            } ?: return@withContext null
            destination.absolutePath
        } catch (_: Exception) {
            destination.delete()
            null
        }
    }

    suspend fun saveXrayBitmap(
        context: Context,
        dogId: Long,
        bitmap: Bitmap,
        suffix: String = "xray"
    ): String? = withContext(Dispatchers.IO) {
        val dir = medicalRecordsDirectory(context)
        val safeSuffix = suffix.replace(Regex("[^A-Za-z0-9_-]+"), "_").take(20)
        val destination = File(dir, "xray_${dogId}_${System.currentTimeMillis()}_$safeSuffix.jpg")
        try {
            FileOutputStream(destination).use { output ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 92, output)
            }
            destination.absolutePath
        } catch (_: Exception) {
            destination.delete()
            null
        }
    }

    suspend fun saveXrayBytes(
        context: Context,
        dogId: Long,
        bytes: ByteArray,
        extension: String = "jpg",
        suffix: String = "extracted"
    ): String? = withContext(Dispatchers.IO) {
        if (bytes.isEmpty()) return@withContext null
        val dir = medicalRecordsDirectory(context)
        val destination = File(dir, "xray_${dogId}_${System.currentTimeMillis()}_$suffix.$extension")
        try {
            FileOutputStream(destination).use { it.write(bytes) }
            destination.absolutePath
        } catch (_: Exception) {
            destination.delete()
            null
        }
    }

    private fun queryDisplayName(resolver: android.content.ContentResolver, uri: Uri): String? {
        return runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && cursor.moveToFirst()) cursor.getString(idx) else null
            }
        }.getOrNull()?.takeIf { it.isNotBlank() }
    }

    fun inferMimeTypeFromFileName(fileName: String): String {
        val lower = fileName.lowercase()
        return when {
            lower.endsWith(".pdf") -> "application/pdf"
            lower.endsWith(".txt") -> "text/plain"
            lower.endsWith(".csv") -> "text/csv"
            lower.endsWith(".html") || lower.endsWith(".htm") -> "text/html"
            lower.endsWith(".rtf") -> "application/rtf"
            lower.endsWith(".json") -> "application/json"
            lower.endsWith(".png") -> "image/png"
            lower.endsWith(".webp") -> "image/webp"
            lower.endsWith(".jpg") || lower.endsWith(".jpeg") -> "image/jpeg"
            else -> "application/octet-stream"
        }
    }

    private fun inferExtension(displayName: String, mimeType: String): String {
        val existing = displayName.substringAfterLast('.', "").lowercase()
        if (existing.matches(Regex("[a-z0-9]{2,5}"))) {
            return existing
        }
        return when {
            mimeType.equals("application/pdf", ignoreCase = true) -> "pdf"
            mimeType.contains("plain", ignoreCase = true) -> "txt"
            mimeType.contains("csv", ignoreCase = true) -> "csv"
            mimeType.contains("html", ignoreCase = true) -> "html"
            mimeType.contains("rtf", ignoreCase = true) -> "rtf"
            mimeType.contains("png", ignoreCase = true) -> "png"
            mimeType.contains("webp", ignoreCase = true) -> "webp"
            mimeType.startsWith("image/", ignoreCase = true) -> "jpg"
            else -> "dat"
        }
    }

    private fun copyFileToAppDir(
        context: Context,
        dirName: String,
        fileName: String,
        sourceFile: File,
        deleteSourceAfterCopy: Boolean
    ): String? {
        if (!sourceFile.exists() || sourceFile.length() <= 0L) return null
        val targetDir = File(context.filesDir, dirName).apply { mkdirs() }
        val destination = File(targetDir, fileName)
        return try {
            FileInputStream(sourceFile).use { input ->
                FileOutputStream(destination).use { output ->
                    input.copyTo(output)
                }
            }
            if (deleteSourceAfterCopy) {
                sourceFile.delete()
            }
            destination.absolutePath
        } catch (_: Exception) {
            destination.delete()
            null
        }
    }

    private fun saveAvatarBitmap(
        context: Context,
        dogId: Long,
        decoded: Bitmap
    ): String? {
        val avatarDir = File(context.filesDir, AVATAR_DIR).apply { mkdirs() }
        val destination = File(avatarDir, "dog_${dogId}_${System.currentTimeMillis()}.jpg")
        return try {
            FileOutputStream(destination).use { out ->
                decoded.compress(Bitmap.CompressFormat.JPEG, 90, out)
            }
            destination.absolutePath
        } catch (_: Exception) {
            destination.delete()
            null
        } finally {
            decoded.recycle()
        }
    }

    private fun decodeDownsampledBitmap(
        resolver: android.content.ContentResolver,
        uri: Uri,
        maxDimensionPx: Int
    ): Bitmap? {
        val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOptions)
        } ?: return null

        val width = boundsOptions.outWidth
        val height = boundsOptions.outHeight
        if (width <= 0 || height <= 0) return null

        var sampleSize = 1
        while (width / sampleSize > maxDimensionPx * 2 || height / sampleSize > maxDimensionPx * 2) {
            sampleSize *= 2
        }

        val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        return resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOptions)
        }
    }

    private fun decodeDownsampledBitmap(
        file: File,
        maxDimensionPx: Int
    ): Bitmap? {
        val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, boundsOptions)

        val width = boundsOptions.outWidth
        val height = boundsOptions.outHeight
        if (width <= 0 || height <= 0) return null

        var sampleSize = 1
        while (width / sampleSize > maxDimensionPx * 2 || height / sampleSize > maxDimensionPx * 2) {
            sampleSize *= 2
        }

        val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        return BitmapFactory.decodeFile(file.absolutePath, decodeOptions)
    }
}
