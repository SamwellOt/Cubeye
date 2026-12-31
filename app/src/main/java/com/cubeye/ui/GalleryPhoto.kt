package com.cubeye.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal const val PHOTO_ERROR = "Não consegui abrir esta imagem. Escolha outra foto."

/** Largest power-of-two reduction that keeps the short side at [minSide] px or more. */
internal fun photoSampleSize(width: Int, height: Int, minSide: Int = 480): Int {
    var size = 1
    while (minOf(width, height) / (size * 2) >= minSide) size *= 2
    return size
}

/**
 * Decodes a gallery photo off the main thread, reduced to the size the sampler
 * needs and upright: cameras usually store portrait photos sideways plus an
 * EXIF tag, and reading them as stored would rotate the nine stickers.
 */
internal suspend fun loadPhoto(context: Context, uri: Uri): Bitmap? = withContext(Dispatchers.IO) {
    runCatching {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
        val options = BitmapFactory.Options().apply {
            inSampleSize = photoSampleSize(bounds.outWidth, bounds.outHeight)
        }
        val stored = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
            ?: return@runCatching null
        val degrees = runCatching {
            resolver.openInputStream(uri)?.use { ExifInterface(it).rotationDegrees }
        }.getOrNull() ?: 0
        if (degrees == 0) {
            stored
        } else {
            val matrix = Matrix().apply { postRotate(degrees.toFloat()) }
            Bitmap.createBitmap(stored, 0, 0, stored.width, stored.height, matrix, true)
        }
    }.getOrNull()
}
