package com.example.trafficdemo.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import java.io.File

object BitmapUtils {

    private const val MAX_DIM = 1280

    fun uriToBitmap(context: Context, uri: Uri): Bitmap? = runCatching {
        val stream = context.contentResolver.openInputStream(uri) ?: return null
        val bitmap = BitmapFactory.decodeStream(stream)
        stream.close()
        val rotated = fixExifRotation(context, uri, bitmap)
        ensureMaxSize(rotated)
    }.getOrNull()

    fun createTempImageUri(context: Context): Uri {
        val dir = File(context.cacheDir, "images").apply { mkdirs() }
        val file = File(dir, "capture_${System.currentTimeMillis()}.jpg")
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    private fun fixExifRotation(context: Context, uri: Uri, bmp: Bitmap): Bitmap {
        val degrees = runCatching {
            val input = context.contentResolver.openInputStream(uri) ?: return bmp
            val exif = ExifInterface(input)
            input.close()
            when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
        }.getOrDefault(0f)
        if (degrees == 0f) return bmp
        val matrix = Matrix().apply { postRotate(degrees) }
        return Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, matrix, true)
    }

    private fun ensureMaxSize(bmp: Bitmap): Bitmap {
        val w = bmp.width; val h = bmp.height
        if (w <= MAX_DIM && h <= MAX_DIM) return bmp
        val scale = MAX_DIM.toFloat() / maxOf(w, h)
        return Bitmap.createScaledBitmap(bmp, (w * scale).toInt(), (h * scale).toInt(), true)
    }
}
