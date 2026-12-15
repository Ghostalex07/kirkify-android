package com.ghostalex07.kirkify.data.photo

import android.graphics.Bitmap
import androidx.core.graphics.scale
import android.graphics.BitmapFactory
import java.io.File
import kotlin.math.max

/**
 * Decodes the prepared file for on-screen preview at a bounded sample size so
 * the UI never loads the full prepared bitmap just to draw a phone-width card.
 */
object PhotoPreviewDecoder {
    fun decode(path: String, maxSidePx: Int = 1280): Bitmap? {
        require(maxSidePx > 0)
        val file = File(path)
        if (!file.isFile) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        val longest = max(bounds.outWidth, bounds.outHeight)
        while (longest / (sample * 2) >= maxSidePx) sample *= 2
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        val decoded = runCatching { BitmapFactory.decodeFile(path, options) }.getOrNull()
            ?: return null
        val decodedLongest = max(decoded.width, decoded.height)
        if (decodedLongest <= maxSidePx) return decoded
        val scale = maxSidePx.toFloat() / decodedLongest.toFloat()
        val width = max(1, (decoded.width * scale).toInt())
        val height = max(1, (decoded.height * scale).toInt())
        val scaled = decoded.scale(width, height, true)
        if (scaled !== decoded) decoded.recycle()
        return scaled
    }
}
