package com.ghostalex07.kirkify.data.processing

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.ghostalex07.kirkify.domain.model.ResultId
import com.ghostalex07.kirkify.domain.processing.FaceRejectReason
import com.ghostalex07.kirkify.domain.processing.FaceWarning
import com.ghostalex07.kirkify.domain.processing.LocalProcessingResult
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AndroidResultStoreTest {
    @get:Rule
    val temp = TemporaryFolder()

    private lateinit var resultsDir: File

    @Before
    fun setUp() {
        resultsDir = temp.newFolder("results")
    }

    private fun store() = AndroidResultStore(resultsDir, Dispatchers.Unconfined)

    @Test
    fun `save writes jpeg and metadata atomically without temp files`() = runBlocking {
        val bytes = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 1, 2, 3, 0xFF.toByte(), 0xD9.toByte())
        val result = store().saveJpeg(
            jpegBytes = bytes,
            effectId = "test_only_fixture",
            width = 640,
            height = 480,
            facesDetected = 2,
            facesSwapped = 1,
            facesRejected = 1,
            rejectionReasons = listOf(FaceRejectReason.STRONG_PROFILE),
            warnings = listOf(FaceWarning.MODERATE_YAW),
            isTestOnly = true,
        )
        assertTrue(result is LocalProcessingResult.Success)
        val photo = (result as LocalProcessingResult.Success).value
        assertTrue(photo.isTestOnly)
        assertEquals(2, photo.facesDetected)
        assertEquals(1, photo.facesSwapped)
        assertEquals(1, photo.facesRejected)
        assertEquals(listOf(FaceRejectReason.STRONG_PROFILE), photo.rejectionReasons)
        assertEquals(listOf(FaceWarning.MODERATE_YAW), photo.warnings)
        val jpegFile = File(photo.localPath)
        assertTrue(jpegFile.isFile)
        assertTrue(jpegFile.readBytes().contentEquals(bytes))
        val metaFile = File(resultsDir, "${photo.resultId.value}.json")
        assertTrue(metaFile.isFile)
        val meta = JSONObject(metaFile.readText())
        assertEquals("test_only_fixture", meta.getString("effectId"))
        assertEquals(1, meta.getInt("facesSwapped"))
        assertEquals(true, meta.getBoolean("isTestOnly"))
        assertTrue(meta.getJSONArray("rejectionReasons").getString(0) == "STRONG_PROFILE")
        assertFalse(resultsDir.listFiles().orEmpty().any { it.name.endsWith(".tmp") })
    }

    @Test
    fun `delete removes result files and cleanup removes stale temp files`() = runBlocking {
        val result = store().saveJpeg(
            byteArrayOf(1, 2, 3), "kirk", 10, 10, 1, 1, 0, emptyList(), emptyList(), false,
        ) as LocalProcessingResult.Success
        val id = result.value.resultId
        assertTrue(File(resultsDir, "${id.value}.jpg").isFile)
        store().delete(id)
        assertFalse(File(resultsDir, "${id.value}.jpg").exists())
        assertFalse(File(resultsDir, "${id.value}.json").exists())

        val tmp = File(resultsDir, ".stale.tmp")
        tmp.writeText("temp")
        store().cleanupOrphans()
        assertFalse(tmp.exists())
    }

    @Test
    fun `empty jpeg is a typed storage failure`() = runBlocking {
        val result = store().saveJpeg(
            ByteArray(0), "kirk", 10, 10, 0, 0, 0, emptyList(), emptyList(), false,
        )
        assertTrue(result is LocalProcessingResult.Failure)
    }
}
