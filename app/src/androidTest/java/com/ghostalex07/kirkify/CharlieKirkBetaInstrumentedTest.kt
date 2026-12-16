package com.ghostalex07.kirkify

import android.content.Context
import android.graphics.BitmapFactory
import android.os.Build
import android.os.Debug
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.ghostalex07.kirkify.domain.model.EffectCatalog
import com.ghostalex07.kirkify.domain.model.PhotoDraft
import com.ghostalex07.kirkify.domain.photo.PreparedPhoto
import com.ghostalex07.kirkify.domain.processing.EffectAvailability
import com.ghostalex07.kirkify.domain.processing.LocalProcessingError
import com.ghostalex07.kirkify.domain.processing.LocalProcessingResult
import com.ghostalex07.kirkify.domain.processing.PipelineStage
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Requires the private Phase 5.3.1 Charlie Kirk beta validation bundle
 * (kirk available_private with 3 embeddings, other 12 pending, no test fixture).
 */
@RunWith(AndroidJUnit4::class)
class CharlieKirkBetaInstrumentedTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context: Context = instrumentation.targetContext
    private val tag = "Phase531Charlie"

    private fun log(message: String) {
        Log.i(tag, message)
    }

    private fun container() = (context.applicationContext as KirkifyApplication).container

    private fun requireCharlieBetaBundle() = runBlocking {
        assumeTrue("Private bundle not bundled in this build", BuildConfig.PRIVATE_BUNDLE_BUNDLED)
        val result = container().effectRepository.state()
        assertTrue("Effect repository failed: $result", result is LocalProcessingResult.Success)
        val state = (result as LocalProcessingResult.Success).value
        val kirk = state.find("kirk")
        assumeTrue(
            "Not a Charlie Kirk beta bundle (kirk not available_private / fixture present)",
            kirk?.availability == EffectAvailability.AvailablePrivate &&
                kirk.isTestOnly == false && state.testFixture == null,
        )
        state
    }

    private fun assetExists(path: String): Boolean = runCatching {
        context.assets.open(path).close()
    }.isSuccess

    private fun copyAssetToCache(file: String): File {
        val out = File(context.cacheDir, "phase531-$file")
        context.assets.open("private-bundle/test/$file").use { input ->
            out.outputStream().use { output -> input.copyTo(output) }
        }
        return out
    }

    private fun prepared(file: String): PreparedPhoto {
        val cached = copyAssetToCache(file)
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(cached.absolutePath, bounds)
        return PreparedPhoto(
            draft = PhotoDraft(file, "image/jpeg", cached.length()),
            localPath = cached.absolutePath,
            widthPx = bounds.outWidth,
            heightPx = bounds.outHeight,
        )
    }

    @Test
    fun betaBundleEnablesOnlyKirkWithThreeEmbeddingsAndNoTestFixture() = runBlocking {
        val state = requireCharlieBetaBundle()
        assertEquals(13, state.options.size)
        assertEquals(EffectCatalog.all.map { it.id }, state.options.map { it.effect.id })
        val kirk = state.find("kirk")!!
        assertEquals(EffectAvailability.AvailablePrivate, kirk.availability)
        assertFalse(kirk.isTestOnly)
        assertEquals(3, kirk.embeddingCount)
        assertTrue(kirk.provenance?.contains("Charlie Kirk") == true)
        assertEquals(12, state.options.count { it.availability == EffectAvailability.PendingResources })
        assertFalse(state.options.filter { it.effect.id != "kirk" }.any { it.isAvailable })
        assertNull(state.testFixture)

        val embeddings = container().effectRepository.embeddingsFor("kirk")
        assertTrue("Kirk embeddings failed: $embeddings", embeddings is LocalProcessingResult.Success)
        val set = (embeddings as LocalProcessingResult.Success).value
        assertEquals(3, set.embeddings.size)
        assertFalse(set.isTestOnly)
        set.embeddings.forEach { emb ->
            assertEquals(512, emb.values.size)
            assertTrue(emb.values.all { it.isFinite() })
            val norm = kotlin.math.sqrt(emb.values.fold(0.0) { acc, v -> acc + v.toDouble() * v })
            assertTrue("Unexpected embedding norm $norm", norm in 5.0..50.0)
            log("KIRK_EMBEDDING dim=512 finite=true norm=${"%.4f".format(norm)}")
        }
        val other = container().effectRepository.embeddingsFor("beast")
        assertTrue(other is LocalProcessingResult.Failure)
        assertEquals(
            LocalProcessingError.EffectUnavailable,
            (other as LocalProcessingResult.Failure).error,
        )
    }

    @Test
    fun charlieKirkProcessesAuthorizedSingleFaceAndExports() = runBlocking {
        requireCharlieBetaBundle()
        val path = "private-bundle/test/williams_target.jpg"
        assumeTrue("Missing private test asset $path", assetExists(path))
        val photo = prepared("williams_target.jpg")
        val pssBefore = Debug.getPss()
        val stages = ArrayList<PipelineStage>()
        val started = System.nanoTime()
        val result = container().localPhotoProcessor.process(photo, "kirk") { stages.add(it) }
        val totalMs = (System.nanoTime() - started) / 1_000_000L
        val pssAfter = Debug.getPss()
        assertTrue("Charlie Kirk pipeline failed: $result", result is LocalProcessingResult.Success)
        val processed = (result as LocalProcessingResult.Success).value
        assertEquals("kirk", processed.effectId)
        assertFalse(processed.isTestOnly)
        assertEquals(1, processed.facesDetected)
        assertEquals(1, processed.facesSwapped)
        assertEquals(0, processed.facesRejected)
        assertEquals(photo.widthPx, processed.width)
        assertEquals(photo.heightPx, processed.height)
        val resultFile = File(processed.localPath)
        assertTrue(resultFile.isFile && resultFile.length() > 0)
        assertTrue(stages.contains(PipelineStage.Detecting))
        assertTrue(stages.any { it is PipelineStage.SwappingFace })
        assertTrue(stages.any { it is PipelineStage.BlendingFace })
        assertTrue(stages.contains(PipelineStage.Saving))
        val bitmap = BitmapFactory.decodeFile(resultFile.absolutePath)
        assertNotNull(bitmap)
        assertEquals(processed.width, bitmap!!.width)
        assertEquals(processed.height, bitmap.height)
        bitmap.recycle()
        val export = container().resultExporter.exportToGallery(processed)
        assertTrue("Export failed: $export", export is LocalProcessingResult.Success)
        log(
            "CHARLIE_PIPELINE device=${Build.MANUFACTURER} ${Build.MODEL} sdk=${Build.VERSION.SDK_INT} " +
                "abi=${Build.SUPPORTED_ABIS.joinToString(",")} totalMs=$totalMs pssBefore=$pssBefore " +
                "pssAfter=$pssAfter resultBytes=${resultFile.length()} " +
                "exportedTo=${(export as LocalProcessingResult.Success).value} " +
                "stages=${stages.joinToString(",")}",
        )
    }

    @Test
    fun charlieKirkProcessesMultiFaceGroupOnOneSession() = runBlocking {
        requireCharlieBetaBundle()
        val path = "private-bundle/test/sts47_crew.jpg"
        assumeTrue("Missing private test asset $path", assetExists(path))
        val photo = prepared("sts47_crew.jpg")
        val started = System.nanoTime()
        val result = container().localPhotoProcessor.process(photo, "kirk")
        val totalMs = (System.nanoTime() - started) / 1_000_000L
        assertTrue("Charlie Kirk multi-face failed: $result", result is LocalProcessingResult.Success)
        val processed = (result as LocalProcessingResult.Success).value
        assertEquals("kirk", processed.effectId)
        assertFalse(processed.isTestOnly)
        assertEquals(7, processed.facesDetected)
        assertEquals(7, processed.facesSwapped)
        assertEquals(0, processed.facesRejected)
        assertTrue(File(processed.localPath).isFile)
        log(
            "CHARLIE_MULTI sts47_crew detected=${processed.facesDetected} swapped=${processed.facesSwapped} " +
                "rejected=${processed.facesRejected} totalMs=$totalMs",
        )
    }

    @Test
    fun charlieKirkRejectsStrongProfileTargetWithoutSaving() = runBlocking {
        requireCharlieBetaBundle()
        val path = "private-bundle/test/bigfoot_profile.jpg"
        assumeTrue("Missing private test asset $path", assetExists(path))
        val photo = prepared("bigfoot_profile.jpg")
        val result = container().localPhotoProcessor.process(photo, "kirk")
        assertTrue("Strong profile should be rejected, got $result", result is LocalProcessingResult.Failure)
        val error = (result as LocalProcessingResult.Failure).error
        assertTrue("Expected NoUsableFace, got $error", error is LocalProcessingError.NoUsableFace)
        assertEquals(listOf("STRONG_PROFILE"), (error as LocalProcessingError.NoUsableFace).reasons)
    }

    private fun resultFileCount(): Int =
        File(context.filesDir, "results").listFiles()?.count { it.isFile && it.name.endsWith(".jpg") } ?: 0

    @Test
    fun unavailableEffectReturnsTypedErrorAndDoesNotSave() = runBlocking {
        requireCharlieBetaBundle()
        val photo = prepared("williams_target.jpg")
        val before = resultFileCount()
        val result = container().localPhotoProcessor.process(photo, "beast")
        assertTrue("Expected failure for disabled effect, got $result", result is LocalProcessingResult.Failure)
        assertEquals(
            LocalProcessingError.EffectUnavailable,
            (result as LocalProcessingResult.Failure).error,
        )
        assertEquals(before, resultFileCount())
    }

    @Test
    fun cancellationBeforeSwapReturnsNoResultAndSavesNothing() = runBlocking {
        requireCharlieBetaBundle()
        val photo = prepared("williams_target.jpg")
        val before = resultFileCount()
        var cancelled = false
        var job: Job? = null
        job = launch(Dispatchers.Default, start = CoroutineStart.LAZY) {
            try {
                container().localPhotoProcessor.process(photo, "kirk") { stage ->
                    if (stage is PipelineStage.SwappingFace) {
                        job?.cancel()
                    }
                }
            } catch (e: CancellationException) {
                cancelled = true
                throw e
            }
        }
        job.start()
        job.join()
        assertTrue("Pipeline should have been cancelled", cancelled)
        assertTrue(job.isCancelled)
        assertEquals(before, resultFileCount())
    }
}
