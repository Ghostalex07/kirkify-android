package com.ghostalex07.kirkify.data.processing

import android.app.Application
import android.content.Intent
import androidx.core.content.IntentCompat
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.ghostalex07.kirkify.R
import com.ghostalex07.kirkify.domain.model.ResultId
import com.ghostalex07.kirkify.domain.processing.ProcessedPhoto
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

@RunWith(AndroidJUnit4::class)
class AndroidResultSharerTest {

    private val app: Application = ApplicationProvider.getApplicationContext()

    @Before
    fun clearFileProviderCache() {
        val cacheField = androidx.core.content.FileProvider::class.java.getDeclaredField("sCache")
        cacheField.isAccessible = true
        (cacheField.get(null) as MutableMap<*, *>).clear()
    }

    private fun resultFor(file: File) = ProcessedPhoto(
        resultId = ResultId("res-share"),
        localPath = file.absolutePath,
        width = 64,
        height = 64,
        effectId = "kirk",
        facesDetected = 1,
        facesSwapped = 1,
        facesRejected = 0,
        rejectionReasons = emptyList(),
        warnings = emptyList(),
        isTestOnly = false,
    )

    @Test
    fun `missing result file fails cleanly without launching a share sheet`() {
        val missing = File(app.filesDir, "results/missing.jpg")
        assertFalse(AndroidResultSharer.shareResult(app, resultFor(missing)))
        assertTrue(shadowOf(app).nextStartedActivity == null)
    }

    @Test
    fun `existing private result is shared through a chooser with a read grant`() {
        val dir = File(app.filesDir, "results").apply { mkdirs() }
        val file = File(dir, "share-test.jpg").apply { writeBytes(byteArrayOf(1, 2, 3)) }

        assertTrue(AndroidResultSharer.shareResult(app, resultFor(file)))

        val chooser = shadowOf(app).nextStartedActivity
        assertNotNull(chooser)
        assertEquals(Intent.ACTION_CHOOSER, chooser.action)
        assertEquals(
            app.getString(R.string.share_result_chooser_title),
            chooser.getCharSequenceExtra(Intent.EXTRA_TITLE),
        )
        val send = IntentCompat.getParcelableExtra(chooser, Intent.EXTRA_INTENT, Intent::class.java)
        assertNotNull(send)
        assertEquals(Intent.ACTION_SEND, send!!.action)
        assertEquals("image/jpeg", send.type)
        assertTrue(send.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
        assertNotNull(send.clipData)
        assertTrue(send.clipData!!.getItemAt(0).uri.toString().contains("results/share-test.jpg"))
    }
}
