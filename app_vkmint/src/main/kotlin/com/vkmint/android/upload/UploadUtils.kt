package com.vkmint.android.upload

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.provider.MediaStore
import android.util.Log
import androidx.core.graphics.scale
import androidx.core.net.toUri
import androidx.exifinterface.media.ExifInterface
import com.vkmint.common.contentLength
import com.vkmint.common.getString
import com.vkmint.android.model.LocalPhoto
import com.vkmint.common.nonNullNoEmpty
import com.vkmint.android.util.IOUtils.closeStreamQuietly
import com.vkmint.android.util.IOUtils.recycleBitmapQuietly
import okio.Source
import okio.source
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import kotlin.math.roundToInt

object UploadUtils {
    fun copyExif(
        originalExif: ExifInterface,
        width: Int,
        height: Int,
        imageOutputPath: File
    ) {
        val attributes = arrayOf(
            ExifInterface.TAG_F_NUMBER,
            ExifInterface.TAG_DATETIME,
            ExifInterface.TAG_DATETIME_DIGITIZED,
            ExifInterface.TAG_EXPOSURE_TIME,
            ExifInterface.TAG_FLASH,
            ExifInterface.TAG_FOCAL_LENGTH,
            ExifInterface.TAG_GPS_ALTITUDE,
            ExifInterface.TAG_GPS_ALTITUDE_REF,
            ExifInterface.TAG_GPS_DATESTAMP,
            ExifInterface.TAG_GPS_LATITUDE,
            ExifInterface.TAG_GPS_LATITUDE_REF,
            ExifInterface.TAG_GPS_LONGITUDE,
            ExifInterface.TAG_GPS_LONGITUDE_REF,
            ExifInterface.TAG_GPS_PROCESSING_METHOD,
            ExifInterface.TAG_GPS_TIMESTAMP,
            ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY,
            ExifInterface.TAG_MAKE,
            ExifInterface.TAG_MODEL,
            ExifInterface.TAG_SUBSEC_TIME,
            ExifInterface.TAG_SUBSEC_TIME_DIGITIZED,
            ExifInterface.TAG_SUBSEC_TIME_ORIGINAL,
            ExifInterface.TAG_WHITE_BALANCE
        )
        try {
            val newExif = ExifInterface(imageOutputPath)
            var value: String?
            for (attribute in attributes) {
                value = originalExif.getAttribute(attribute)
                if (value.nonNullNoEmpty()) {
                    newExif.setAttribute(attribute, value)
                }
            }
            newExif.setAttribute(ExifInterface.TAG_IMAGE_WIDTH, width.toString())
            newExif.setAttribute(ExifInterface.TAG_IMAGE_LENGTH, height.toString())
            newExif.setAttribute(ExifInterface.TAG_ORIENTATION, "0")
            newExif.saveAttributes()
        } catch (e: IOException) {
            Log.d("Exif upload resize", e.message ?: return)
        }
    }

    fun transformBitmap(pBitmap: Bitmap, transformMatrix: Matrix): Bitmap {
        var bitmap = pBitmap
        try {
            val converted = Bitmap.createBitmap(
                bitmap,
                0,
                0,
                bitmap.width,
                bitmap.height,
                transformMatrix,
                true
            )
            if (!bitmap.sameAs(converted)) {
                bitmap = converted
            }
        } catch (error: OutOfMemoryError) {
            Log.e("Exif upload resize", "transformBitmap: ", error)
        }
        return bitmap
    }

    @Throws(IOException::class)
    fun createStream(context: Context, uri: Uri?): InputStream? {
        val originalStream: InputStream?
        val filef = File((uri ?: return null).path ?: return null)
        originalStream = if (filef.isFile) {
            FileInputStream(filef)
        } else {
            context.contentResolver.openInputStream(uri)
        }
        return originalStream
    }

    @Throws(IOException::class)
    fun openSource(context: Context, uri: Uri?, size: Int): Pair<Long, Source?> {
        val originalLength = uri?.contentLength(context) ?: -1L
        val originalStream: InputStream?
        val file = File((uri ?: return Pair(-1, null)).path ?: return Pair(-1, null))
        originalStream = if (file.isFile) {
            FileInputStream(file)
        } else {
            context.contentResolver.openInputStream(uri)
        }
        if (size == Upload.IMAGE_SIZE_FULL || size == Upload.IMAGE_SIZE_CROPPING) {
            if (file.isFile) {
                closeStreamQuietly(originalStream)
                return Pair(originalLength, file.source())
            }
            return Pair(originalLength, originalStream?.source())
        }
        var bitmap: Bitmap? = null
        var target: Bitmap? = null
        return try {
            bitmap = BitmapFactory.decodeStream(originalStream)
            var originalExif: ExifInterface? = null
            val matrix = Matrix()
            var bApply = false
            try {
                createStream(context, uri)?.use { exifStream ->
                    originalExif = ExifInterface(exifStream)
                    if (originalExif?.rotationDegrees != 0) {
                        matrix.preRotate(originalExif!!.rotationDegrees.toFloat())
                        bApply = true
                    }
                }
            } catch (_: Exception) {
            }
            if (bApply && bitmap != null) {
                bitmap = transformBitmap(bitmap, matrix)
            }
            val safeBitmap = bitmap ?: return Pair(-1, null)
            val tempFile = File(context.externalCacheDir.toString() + File.separator + "scale.jpg")
            if (tempFile.exists()) {
                if (!tempFile.delete()) {
                    throw IOException("Unable to delete old image file")
                }
            }
            if (!tempFile.createNewFile()) {
                throw IOException("Unable to create new file")
            }
            target = scaleDown(safeBitmap, size.toFloat(), true)
            FileOutputStream(tempFile).use { oStream ->
                target.compress(Bitmap.CompressFormat.JPEG, 100, oStream)
                oStream.flush()
            }
            originalExif?.let {
                copyExif(it, safeBitmap.width, safeBitmap.height, tempFile)
            }
            Pair(tempFile.length(), tempFile.source())
        } finally {
            recycleBitmapQuietly(bitmap)
            recycleBitmapQuietly(target)
            closeStreamQuietly(originalStream)
        }
    }

    fun createIntents(
        accountId: Long, destination: UploadDestination, photos: List<LocalPhoto>, size: Int,
        autoCommit: Boolean
    ): List<UploadIntent> {
        val intents: MutableList<UploadIntent> = ArrayList(photos.size)
        for (photo in photos) {
            intents.add(
                UploadIntent(accountId, destination)
                    .setSize(size)
                    .setAutoCommit(autoCommit)
                    .setFileId(photo.imageId)
                    .setFileUri(photo.fullImageUri)
            )
        }
        return intents
    }

    fun createVideoIntents(
        accountId: Long, destination: UploadDestination, path: String?,
        autoCommit: Boolean
    ): List<UploadIntent> {
        val intent = UploadIntent(accountId, destination).setAutoCommit(autoCommit).setFileUri(
            path?.toUri()
        )
        return listOf(intent)
    }

    fun createIntents(
        accountId: Long, destination: UploadDestination, file: String?, size: Int,
        autoCommit: Boolean
    ): List<UploadIntent> {
        val intents: MutableList<UploadIntent> = ArrayList()
        intents.add(
            UploadIntent(accountId, destination)
                .setSize(size)
                .setAutoCommit(autoCommit)
                .setFileUri(file?.toUri())
        )
        return intents
    }

    fun findFileName(context: Context, uri: Uri?): String? {
        uri ?: return null
        var fileName = uri.lastPathSegment
        try {
            val scheme = uri.scheme
            if (scheme == "file") {
                fileName = uri.lastPathSegment
            } else if (scheme == "content") {
                val proj = arrayOf(MediaStore.MediaColumns.DISPLAY_NAME)
                context.contentResolver.query(uri, proj, null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        fileName = cursor.getString(MediaStore.MediaColumns.DISPLAY_NAME)
                    }
                }
            }
        } catch (_: Exception) {
        }
        return fileName
    }

    fun scaleDown(realImage: Bitmap, maxImageSize: Float, filter: Boolean): Bitmap {
        if (realImage.height < maxImageSize && realImage.width < maxImageSize) {
            return realImage
        }
        val ratio = (maxImageSize / realImage.width).coerceAtMost(maxImageSize / realImage.height)
        val width = (ratio * realImage.width).roundToInt()
        val height = (ratio * realImage.height).roundToInt()
        return realImage.scale(width, height, filter)
    }
}