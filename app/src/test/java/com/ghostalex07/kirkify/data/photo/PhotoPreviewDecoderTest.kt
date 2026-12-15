package com.ghostalex07.kirkify.data.photo

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.File
import java.io.FileOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PhotoPreviewDecoderTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
    }

    private fun writeJpeg(name: String, width: Int, height: Int): String {
        val file = File(context.cacheDir, name)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        Canvas(bitmap).drawColor(Color.rgb(10, 80, 160))
        FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.JPEG, 80, it) }
        bitmap.recycle()
        return file.absolutePath
    }

    @Test
    fun `decodes and bounds large preview bitmaps`() {
        val path = writeJpeg("preview_large.jpg", 2000, 1000)
        val bitmap = PhotoPreviewDecoder.decode(path, maxSidePx = 1280)
        assertNotNull(bitmap)
        assertEquals(1280, bitmap!!.width)
        assertEquals(640, bitmap.height)
        bitmap.recycle()
    }

    @Test
    fun `does not upscale small previews`() {
        val path = writeJpeg("preview_small.jpg", 320, 180)
        val bitmap = PhotoPreviewDecoder.decode(path, maxSidePx = 1280)
        assertNotNull(bitmap)
        assertEquals(320, bitmap!!.width)
        assertEquals(180, bitmap.height)
        bitmap.recycle()
    }

    @Test
    fun `missing or corrupt preview files return null`() {
        assertNull(PhotoPreviewDecoder.decode(File(context.cacheDir, "missing.jpg").absolutePath))
        val corrupt = File(context.cacheDir, "corrupt_preview.jpg")
        corrupt.writeBytes("not an image".toByteArray())
        assertNull(PhotoPreviewDecoder.decode(corrupt.absolutePath))
        corrupt.delete()
    }
}
