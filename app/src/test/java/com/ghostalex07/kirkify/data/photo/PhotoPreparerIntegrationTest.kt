package com.ghostalex07.kirkify.data.photo

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.ghostalex07.kirkify.domain.photo.PhotoPreparationError
import com.ghostalex07.kirkify.domain.photo.PhotoPreparationOutcome
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PhotoPreparerIntegrationTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        File(context.cacheDir, "prepared").deleteRecursively()
        // Robolectric gives each test a new cache directory while FileProvider
        // caches path strategies statically; clear it so each test is isolated.
        val cacheField = androidx.core.content.FileProvider::class.java.getDeclaredField("sCache")
        cacheField.isAccessible = true
        (cacheField.get(null) as MutableMap<*, *>).clear()
    }

    private fun jpegBytes(width: Int = 300, height: Int = 200): ByteArray {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        Canvas(bitmap).drawColor(Color.rgb(90, 40, 120))
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 85, out)
        bitmap.recycle()
        return out.toByteArray()
    }

    @Test
    fun `reads a camera fileprovider uri end to end and deletes the capture`() = runBlocking {
        val store = AndroidCameraCaptureStore(context)
        val target = store.newCaptureTarget()
        assertNotNull(target)
        target!!
        File(target.path).writeBytes(jpegBytes())

        val preparer = AndroidPhotoPreparer(context)
        val preparerResult = preparer.prepare(target.uri)
        assertTrue("Unexpected result $preparerResult", preparerResult is PhotoPreparationOutcome.Success)
        val photo = (preparerResult as PhotoPreparationOutcome.Success).photo
        assertEquals(300, photo.widthPx)
        assertEquals(200, photo.heightPx)
        assertTrue(File(photo.localPath).isFile)
        assertTrue(target.uri.startsWith("content://"))

        store.delete(target)
        assertTrue(!File(target.path).exists())
        preparer.discard(photo)
        assertTrue(!File(photo.localPath).exists())
    }

    @Test
    fun `missing content uri maps to source unavailable`() = runBlocking {
        val preparer = AndroidPhotoPreparer(context)
        val result = preparer.prepare("content://com.example.missing/photos/${UUID.randomUUID()}")
        assertTrue(result is PhotoPreparationOutcome.Failure)
        assertEquals(PhotoPreparationError.SourceUnavailable, (result as PhotoPreparationOutcome.Failure).error)
    }

    @Test
    fun `abandoned camera captures are cleaned by age`() {
        val store = AndroidCameraCaptureStore(context, maxAgeMillis = 60_000L)
        val oldTarget = store.newCaptureTarget()!!
        val freshTarget = store.newCaptureTarget()!!
        val oldFile = File(oldTarget.path).apply {
            writeBytes(byteArrayOf(1))
            setLastModified(System.currentTimeMillis() - 120_000L)
        }
        val freshFile = File(freshTarget.path).apply { writeBytes(byteArrayOf(1)) }

        store.cleanupAbandoned()
        assertTrue(!oldFile.exists())
        assertTrue(freshFile.exists())
        store.delete(freshTarget)
    }

    @Test
    fun `delete refuses files outside the camera capture directory`() {
        val store = AndroidCameraCaptureStore(context)
        val outside = File(context.cacheDir, "not_a_capture.jpg").apply { writeBytes(byteArrayOf(1)) }
        val target = com.ghostalex07.kirkify.domain.photo.CameraCaptureTarget(
            uri = "content://unused",
            path = outside.absolutePath,
        )
        store.delete(target)
        assertTrue(outside.exists())
        outside.delete()
    }
}
