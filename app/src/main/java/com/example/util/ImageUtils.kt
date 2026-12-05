package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import java.io.ByteArrayOutputStream
import kotlin.math.min

object ImageUtils {

    /**
     * Compresses a captured Bitmap into a clean Base64 JPEG string (< 400KB)
     * so speedometer verification images persist reliably in Firestore and display in Admin Dashboard.
     */
    fun bitmapToCompressedBase64(bitmap: Bitmap, maxDimension: Int = 720, quality: Int = 68): String {
        val scaled = scaleBitmap(bitmap, maxDimension)
        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
        val bytes = out.toByteArray()
        return Base64.encodeToString(bytes, Base64.NO_WRAP)
    }

    fun uriToCompressedBase64(context: Context, uri: Uri, maxDimension: Int = 720, quality: Int = 68): String? {
        return try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val decoded = BitmapFactory.decodeStream(stream) ?: return null
                bitmapToCompressedBase64(decoded, maxDimension, quality)
            }
        } catch (_: Exception) {
            null
        }
    }

    fun decodeBase64ToBitmap(base64String: String): Bitmap? {
        if (base64String.isBlank()) return null
        return try {
            val clean = base64String.substringAfter("base64,", base64String)
            val bytes = Base64.decode(clean, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } catch (_: Exception) {
            null
        }
    }

    private fun scaleBitmap(bitmap: Bitmap, maxDimension: Int): Bitmap {
        val width = bitmap.width
        val height = bitmap.height
        if (width <= maxDimension && height <= maxDimension) return bitmap
        val ratio = min(maxDimension.toFloat() / width, maxDimension.toFloat() / height)
        val targetW = (width * ratio).toInt().coerceAtLeast(1)
        val targetH = (height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
    }
}
