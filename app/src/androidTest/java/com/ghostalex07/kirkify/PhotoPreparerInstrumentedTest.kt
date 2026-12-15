package com.ghostalex07.kirkify

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.provider.MediaStore
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.ghostalex07.kirkify.data.photo.AndroidCameraCaptureStore
import com.ghostalex07.kirkify.data.photo.AndroidPhotoPreparer
import com.ghostalex07.kirkify.domain.photo.PhotoPreparationOutcome
import java.io.ByteArrayOutputStream
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Real-device checks for the Phase 3 local pipeline. Run with
 * `./gradlew :app:connectedDebugAndroidTest` on an emulator/device.
 */
@RunWith(AndroidJUnit4::class)
class PhotoPreparerInstrumentedTest {

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context: Context = instrumentation.targetContext
    private val testContext: Context = instrumentation.context

    @Test
    fun heicFixtureConvertsToJpegThroughRealContentResolver() = runBlocking {
        val bytes = testContext.assets.open("tiny.heic").use { it.readBytes() }
        val captureStore = AndroidCameraCaptureStore(context)
        val target = captureStore.newCaptureTarget()
        assertNotNull(target)
        target!!
        val preparer = AndroidPhotoPreparer(context)
        try {
            File(target.path).writeBytes(bytes)
            val outcome = preparer.prepare(target.uri)
            assertTrue("HEIC should convert on API 28+ (got $outcome)", outcome is PhotoPreparationOutcome.Success)
            val photo = (outcome as PhotoPreparationOutcome.Success).photo
            assertEquals("image/jpeg", photo.draft.mimeType)
            assertEquals(64, photo.widthPx)
            assertEquals(48, photo.heightPx)
            val file = File(photo.localPath)
            assertTrue(file.isFile)
            val header = file.inputStream().use { input -> ByteArray(3).also { input.read(it) } }
            assertEquals(0xFF.toByte(), header[0])
            assertEquals(0xD8.toByte(), header[1])
            assertEquals(0xFF.toByte(), header[2])
            preparer.discard(photo)
            assertTrue(!file.exists())
        } finally {
            captureStore.delete(target)
        }
    }

    @Test
    fun jpegCaptureRoundTripThroughFileProvider() = runBlocking {
        val bitmap = Bitmap.createBitmap(600, 400, Bitmap.Config.ARGB_8888)
        Canvas(bitmap).drawColor(Color.rgb(20, 120, 70))
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 85, out)
        bitmap.recycle()

        val captureStore = AndroidCameraCaptureStore(context)
        val target = captureStore.newCaptureTarget()
        assertNotNull(target)
        target!!
        val preparer = AndroidPhotoPreparer(context)
        try {
            File(target.path).writeBytes(out.toByteArray())
            val outcome = preparer.prepare(target.uri)
            assertTrue(outcome is PhotoPreparationOutcome.Success)
            val photo = (outcome as PhotoPreparationOutcome.Success).photo
            assertEquals(600, photo.widthPx)
            assertEquals(400, photo.heightPx)
            assertTrue(photo.draft.sizeBytes <= 10L * 1024L * 1024L)
            preparer.discard(photo)
        } finally {
            captureStore.delete(target)
        }
    }

    @Test
    fun deviceExposesCameraIntentAndPhotoPicker() {
        val camera = Intent(MediaStore.ACTION_IMAGE_CAPTURE)
            .resolveActivity(context.packageManager)
        assertNotNull("Expected a system camera app on the test device", camera)

        val picker = Intent(MediaStore.ACTION_PICK_IMAGES)
            .resolveActivity(context.packageManager)
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            assertNotNull("Expected the Android photo picker on API 33+", picker)
        }
    }
}
