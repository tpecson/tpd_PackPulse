package com.tapocdev.packpulse.data.storage

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.File
import java.io.FileOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object DogMediaStorage {
    private const val AVATAR_DIR = "dog_avatars"
    private const val GROWTH_PHOTOS_DIR = "growth_photos"
    private const val SYMPTOM_MEDIA_DIR = "symptom_media"
    private const val MAX_AVATAR_DIMENSION_PX = 512

    suspend fun saveDogAvatarFromUri(
        context: Context,
        dogId: Long,
        sourceUri: Uri
    ): String? = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val avatarDir = File(context.filesDir, AVATAR_DIR).apply { mkdirs() }
        val destination = File(avatarDir, "dog_${dogId}_${System.currentTimeMillis()}.jpg")

        val decoded = decodeDownsampledBitmap(resolver, sourceUri, MAX_AVATAR_DIMENSION_PX)
            ?: return@withContext null

        try {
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

    fun isVideoPath(path: String): Boolean {
        val lower = path.lowercase()
        return lower.endsWith(".mp4") || lower.endsWith(".mov") || lower.endsWith(".mkv") || lower.endsWith(".webm")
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
}
