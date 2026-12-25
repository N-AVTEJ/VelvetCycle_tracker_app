package com.example.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream

data class SquareCropRect(
    val left: Int,
    val top: Int,
    val size: Int
)

/**
 * Local-only profile photo and avatar helper for VelvetCycle.
 * Photos are cropped 1:1 and saved privately to internal filesDir/profile.jpg;
 * nothing is ever uploaded externally.
 */
object ProfileAvatarHelper {
    const val PROFILE_FILE_NAME = "profile.jpg"
    const val CAMERA_TEMP_FILE_NAME = "camera_profile_capture.jpg"
    const val KEY_PROFILE_PHOTO_PATH = "profile_photo_path"
    const val KEY_PROFILE_AVATAR_EMOJI = "profile_avatar_emoji"
    const val KEY_PROFILE_PHOTO_VERSION = "profile_photo_version"
    const val KEY_CAMERA_PERMISSION_DENIED = "camera_permission_denied"

    /**
     * Built-in non-photo avatars (starting with water drop per user preference),
     * so users are never forced to take or upload a real photo.
     */
    val PRESET_AVATARS = listOf(
        "💧", "🌸", "🪷", "🌙", "🌿", "✨", "🦋", "💕"
    )

    fun getInitialLetter(userName: String): String {
        val firstChar = userName.trim().firstOrNull { it.isLetterOrDigit() }
        return firstChar?.uppercaseChar()?.toString() ?: "V"
    }

    fun calculateSquareCropRect(width: Int, height: Int): SquareCropRect {
        if (width <= 0 || height <= 0) return SquareCropRect(0, 0, 0)
        val side = minOf(width, height)
        val left = (width - side) / 2
        val top = (height - side) / 2
        return SquareCropRect(left = left, top = top, size = side)
    }

    fun getProfilePhotoFile(context: Context): File {
        return File(context.filesDir, PROFILE_FILE_NAME)
    }

    fun hasSavedProfilePhoto(photoPath: String?): Boolean {
        if (photoPath.isNullOrBlank()) return false
        return try {
            val file = File(photoPath)
            file.exists() && file.length() > 0L
        } catch (_: Exception) {
            false
        }
    }

    fun createTempCameraFileAndUri(context: Context): Pair<File, Uri> {
        val tempFile = File(context.cacheDir, CAMERA_TEMP_FILE_NAME)
        if (tempFile.exists()) {
            tempFile.delete()
        }
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            tempFile
        )
        return tempFile to uri
    }

    fun saveUriAsSquareProfileJpeg(
        context: Context,
        uri: Uri,
        maxSidePx: Int = 512,
        quality: Int = 70
    ): String? {
        return try {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOpts)
            }

            if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) {
                return null
            }

            val sampleSize = computeInSampleSize(
                rawWidth = boundsOpts.outWidth,
                rawHeight = boundsOpts.outHeight,
                targetSize = maxSidePx * 2
            )

            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return null

            val rotationDegrees = readExifRotationDegrees(context, uri)
            val oriented = if (rotationDegrees != 0f) {
                val matrix = Matrix().apply { postRotate(rotationDegrees) }
                Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true).also {
                    if (it !== decoded) decoded.recycle()
                }
            } else {
                decoded
            }

            val cropRect = calculateSquareCropRect(oriented.width, oriented.height)
            if (cropRect.size <= 0) {
                oriented.recycle()
                return null
            }

            val squareBitmap = Bitmap.createBitmap(
                oriented,
                cropRect.left,
                cropRect.top,
                cropRect.size,
                cropRect.size
            )
            if (squareBitmap !== oriented) {
                oriented.recycle()
            }

            val finalBitmap = if (squareBitmap.width > maxSidePx) {
                Bitmap.createScaledBitmap(squareBitmap, maxSidePx, maxSidePx, true).also {
                    if (it !== squareBitmap) squareBitmap.recycle()
                }
            } else {
                squareBitmap
            }

            val outFile = getProfilePhotoFile(context)
            FileOutputStream(outFile).use { fos ->
                finalBitmap.compress(Bitmap.CompressFormat.JPEG, quality.coerceIn(10, 100), fos)
                fos.flush()
            }
            finalBitmap.recycle()

            outFile.absolutePath
        } catch (_: Exception) {
            null
        }
    }

    fun deleteProfilePhotoFile(context: Context) {
        try {
            val profileFile = getProfilePhotoFile(context)
            if (profileFile.exists()) {
                profileFile.delete()
            }
            val tempCamera = File(context.cacheDir, CAMERA_TEMP_FILE_NAME)
            if (tempCamera.exists()) {
                tempCamera.delete()
            }
        } catch (_: Exception) {
        }
    }

    private fun computeInSampleSize(rawWidth: Int, rawHeight: Int, targetSize: Int): Int {
        var inSampleSize = 1
        val minDim = minOf(rawWidth, rawHeight)
        while (minDim / (inSampleSize * 2) >= targetSize) {
            inSampleSize *= 2
        }
        return inSampleSize.coerceAtLeast(1)
    }

    private fun readExifRotationDegrees(context: Context, uri: Uri): Float {
        return try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val exif = ExifInterface(stream)
                when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            } ?: 0f
        } catch (_: Exception) {
            0f
        }
    }
}
