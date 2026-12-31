package com.example.ui.tools

import com.example.data.AeroMimeTypes

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.runtime.*
import com.example.ui.components.*

internal data class LoadedImage(
    val bitmap: Bitmap,
    val fileSizeBytes: Long,
    val displayName: String,
)

internal enum class CompressFormat(
    val label: String,
    val mime: String,
    val ext: String,
    val isLossy: Boolean,
) {
    JPG("JPG", AeroMimeTypes.JPEG, "jpg", true),
    PNG("PNG", AeroMimeTypes.PNG, "png", false),
    WEBP("WEBP", "image/webp", "webp", true),
}

internal fun loadImageFromUri(context: Context, uri: Uri, maxDim: Int = 2048): LoadedImage? {
    return runCatching {
        var fileSize = 0L
        var name = "Selected image"
        context.contentResolver.query(
            uri,
            arrayOf(OpenableColumns.SIZE, OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null,
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) fileSize = cursor.getLong(sizeIdx)
                if (nameIdx >= 0 && !cursor.isNull(nameIdx)) name = cursor.getString(nameIdx) ?: name
            }
        }
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
        if (opts.outWidth <= 0 || opts.outHeight <= 0) return null
        var sample = 1
        while (opts.outWidth / sample > maxDim || opts.outHeight / sample > maxDim) sample *= 2
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
        val bmp = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, decodeOpts)
        } ?: return null
        LoadedImage(bmp, fileSize, name)
    }.getOrNull()
}

internal fun applyImageTransform(
    source: Bitmap,
    rotationDeg: Int,
    flipH: Boolean,
    flipV: Boolean,
): Bitmap {
    val normRot = ((rotationDeg % 360) + 360) % 360
    if (normRot == 0 && !flipH && !flipV) return source
    val matrix = Matrix().apply {
        val sx = if (flipH) -1f else 1f
        val sy = if (flipV) -1f else 1f
        postScale(sx, sy)
        if (normRot != 0) postRotate(normRot.toFloat())
    }
    return Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
}

