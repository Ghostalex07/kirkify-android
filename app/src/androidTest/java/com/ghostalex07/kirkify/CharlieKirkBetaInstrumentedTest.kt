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
import java.security.MessageDigest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Requires a private validation bundle with kirk available_private (3 embeddings),
 * no test fixture; Phase 5.5 bundle also enables additional validated effects.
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

    private fun resultFileCount(): Int =
        File(context.filesDir, "results").listFiles()?.count { it.isFile && it.name.endsWith(".jpg") } ?: 0

    private fun tempResultFiles(): List<String> =
        File(context.filesDir, "results").listFiles()
            ?.filter { it.isFile && it.name.endsWith(".tmp") }
            ?.map { it.name }
            .orEmpty()

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun assertResultMetadata(
        processed: com.ghostalex07.kirkify.domain.processing.ProcessedPhoto,
        expectedDetected: Int,
        expectedSwapped: Int,
        expectedRejected: Int,
        expectedEffectId: String = "kirk",
    ) {
        val resultFile = File(processed.localPath)
        val metaFile = File(File(context.filesDir, "results"), "${processed.resultId.value}.json")
        assertTrue("Result JPEG missing: ${resultFile.absolutePath}", resultFile.isFile && resultFile.length() > 0)
        assertTrue("Result metadata missing: ${metaFile.absolutePath}", metaFile.isFile && metaFile.length() > 0)
        val meta = JSONObject(metaFile.readText())
        assertEquals(1, meta.getInt("schemaVersion"))
        assertEquals(processed.resultId.value, meta.getString("resultId"))
        assertEquals(expectedEffectId, meta.getString("effectId"))
        assertFalse(meta.getBoolean("isTestOnly"))
        assertEquals(processed.width, meta.getInt("width"))
        assertEquals(processed.height, meta.getInt("height"))
        assertEquals(expectedDetected, meta.getInt("facesDetected"))
        assertEquals(expectedSwapped, meta.getInt("facesSwapped"))
        assertEquals(expectedRejected, meta.getInt("facesRejected"))
        assertEquals(0, meta.getJSONArray("rejectionReasons").length())
        assertEquals(resultFile.length(), meta.getLong("sizeBytes"))
        assertEquals(sha256(resultFile), meta.getString("sha256"))
        assertTrue("Unexpected temp result files: ${tempResultFiles()}", tempResultFiles().isEmpty())
    }

    @Test
    fun phase55BundleKeepsKirkAndBeastEnabledWithSeparateEmbeddingsAndNoTestFixture() = runBlocking {
        val state = requireCharlieBetaBundle()
        assertEquals(13, state.options.size)
        assertEquals(EffectCatalog.all.map { it.id }, state.options.map { it.effect.id })
        val kirk = state.find("kirk")!!
        val beast = state.find("beast")!!
        val expectedCount = if (state.options.all { it.embeddingCount == 1 }) 1 else 3
        assertEquals(EffectAvailability.AvailablePrivate, kirk.availability)
        assertFalse(kirk.isTestOnly)
        assertEquals(expectedCount, kirk.embeddingCount)
        assertTrue(kirk.provenance?.contains("Charlie Kirk") == true)
        assertEquals(EffectAvailability.AvailablePrivate, beast.availability)
        assertFalse(beast.isTestOnly)
        assertEquals(expectedCount, beast.embeddingCount)
        assertTrue(beast.provenance?.contains("Beast/MrBeast") == true)
        assertFalse(state.options.any { it.isTestOnly })
        assertNull(state.testFixture)
        assertTrue(
            state.options.filter { it.effect.id !in setOf("kirk", "beast") }.all {
                it.embeddingCount == 0 || it.availability == EffectAvailability.AvailablePrivate
            },
        )

        val kirkResult = container().effectRepository.embeddingsFor("kirk")
        assertTrue("Kirk embeddings failed: $kirkResult", kirkResult is LocalProcessingResult.Success)
        val kirkSet = (kirkResult as LocalProcessingResult.Success).value
        assertEquals("kirk", kirkSet.effectId)
        assertEquals(expectedCount, kirkSet.embeddings.size)
        assertFalse(kirkSet.isTestOnly)
        kirkSet.embeddings.forEach { emb ->
            assertEquals(512, emb.values.size)
            assertTrue(emb.values.all { it.isFinite() })
            val norm = kotlin.math.sqrt(emb.values.fold(0.0) { acc, v -> acc + v.toDouble() * v })
            assertTrue("Unexpected Kirk embedding norm $norm", norm in 5.0..50.0)
            log("KIRK_EMBEDDING dim=512 finite=true norm=${"%.4f".format(norm)}")
        }

        val beastResult = container().effectRepository.embeddingsFor("beast")
        assertTrue("Beast embeddings failed: $beastResult", beastResult is LocalProcessingResult.Success)
        val beastSet = (beastResult as LocalProcessingResult.Success).value
        assertEquals("beast", beastSet.effectId)
        assertEquals(expectedCount, beastSet.embeddings.size)
        assertFalse(beastSet.isTestOnly)
        beastSet.embeddings.forEach { emb ->
            assertEquals(512, emb.values.size)
            assertTrue(emb.values.all { it.isFinite() })
            val norm = kotlin.math.sqrt(emb.values.fold(0.0) { acc, v -> acc + v.toDouble() * v })
            assertTrue("Unexpected Beast embedding norm $norm", norm in 5.0..50.0)
            log("BEAST_EMBEDDING dim=512 finite=true norm=${"%.4f".format(norm)}")
        }
        assertFalse(
            "Beast must not reuse Kirk embeddings",
            kirkSet.embeddings[0].values.contentEquals(beastSet.embeddings[0].values),
        )

        val unknown = container().effectRepository.embeddingsFor("not_an_effect")
        assertTrue(unknown is LocalProcessingResult.Failure)
        assertEquals(
            LocalProcessingError.EffectUnavailable,
            (unknown as LocalProcessingResult.Failure).error,
        )
    }

    @Test
    fun beastEffectProcessesAuthorizedSingleFaceAndExports() = runBlocking {
        requireCharlieBetaBundle()
        val path = "private-bundle/test/williams_target.jpg"
        assumeTrue("Missing private test asset $path", assetExists(path))
        val photo = prepared("williams_target.jpg")
        val pssBefore = Debug.getPss()
        val stages = ArrayList<PipelineStage>()
        val started = System.nanoTime()
        val result = container().localPhotoProcessor.process(photo, "beast") { stages.add(it) }
        val totalMs = (System.nanoTime() - started) / 1_000_000L
        val pssAfter = Debug.getPss()
        assertTrue("Beast pipeline failed: $result", result is LocalProcessingResult.Success)
        val processed = (result as LocalProcessingResult.Success).value
        assertEquals("beast", processed.effectId)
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
        assertResultMetadata(
            processed,
            expectedDetected = 1,
            expectedSwapped = 1,
            expectedRejected = 0,
            expectedEffectId = "beast",
        )
        val bitmap = BitmapFactory.decodeFile(resultFile.absolutePath)
        assertNotNull(bitmap)
        assertEquals(processed.width, bitmap!!.width)
        assertEquals(processed.height, bitmap.height)
        bitmap.recycle()
        val export = container().resultExporter.exportToGallery(processed)
        assertTrue("Beast export failed: $export", export is LocalProcessingResult.Success)
        val exportedLocation = (export as LocalProcessingResult.Success).value
        assertEquals("Pictures/Kirkify/kirkify-${processed.resultId.value}.jpg", exportedLocation)
        log(
            "BEAST_PIPELINE device=${Build.MANUFACTURER} ${Build.MODEL} sdk=${Build.VERSION.SDK_INT} " +
                "abi=${Build.SUPPORTED_ABIS.joinToString(",")} totalMs=$totalMs pssBefore=$pssBefore " +
                "pssAfter=$pssAfter resultId=${processed.resultId.value} resultBytes=${resultFile.length()} " +
                "resultSha256=${sha256(resultFile)} exportedTo=$exportedLocation " +
                "stages=${stages.joinToString(",")}",
        )
    }

    @Test
    fun charlieKirkProcessesAuthorizedSingleFaceAndExports() = runBlocking {
        val stateStarted = System.nanoTime()
        requireCharlieBetaBundle()
        val stateMs = (System.nanoTime() - stateStarted) / 1_000_000L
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
        assertResultMetadata(processed, expectedDetected = 1, expectedSwapped = 1, expectedRejected = 0)
        val bitmap = BitmapFactory.decodeFile(resultFile.absolutePath)
        assertNotNull(bitmap)
        assertEquals(processed.width, bitmap!!.width)
        assertEquals(processed.height, bitmap.height)
        bitmap.recycle()
        val export = container().resultExporter.exportToGallery(processed)
        assertTrue("Export failed: $export", export is LocalProcessingResult.Success)
        val exportedLocation = (export as LocalProcessingResult.Success).value
        assertEquals("Pictures/Kirkify/kirkify-${processed.resultId.value}.jpg", exportedLocation)
        log(
            "CHARLIE_PIPELINE device=${Build.MANUFACTURER} ${Build.MODEL} sdk=${Build.VERSION.SDK_INT} " +
                "abi=${Build.SUPPORTED_ABIS.joinToString(",")} stateMs=$stateMs totalMs=$totalMs " +
                "pssBefore=$pssBefore pssAfter=$pssAfter resultId=${processed.resultId.value} " +
                "resultBytes=${resultFile.length()} resultSha256=${sha256(resultFile)} " +
                "exportedTo=$exportedLocation stages=${stages.joinToString(",")}",
        )
    }

    @Test
    fun charlieKirkProcessesMultiFaceGroupOnOneSession() = runBlocking {
        requireCharlieBetaBundle()
        val path = "private-bundle/test/sts47_crew.jpg"
        assumeTrue("Missing private test asset $path", assetExists(path))
        val photo = prepared("sts47_crew.jpg")
        val stages = ArrayList<PipelineStage>()
        val pssBefore = Debug.getPss()
        val started = System.nanoTime()
        val result = container().localPhotoProcessor.process(photo, "kirk") { stages.add(it) }
        val totalMs = (System.nanoTime() - started) / 1_000_000L
        val pssAfter = Debug.getPss()
        assertTrue("Charlie Kirk multi-face failed: $result", result is LocalProcessingResult.Success)
        val processed = (result as LocalProcessingResult.Success).value
        assertEquals("kirk", processed.effectId)
        assertFalse(processed.isTestOnly)
        assertEquals(7, processed.facesDetected)
        assertEquals(7, processed.facesSwapped)
        assertEquals(0, processed.facesRejected)
        val resultFile = File(processed.localPath)
        assertTrue(resultFile.isFile && resultFile.length() > 0)
        assertEquals((1..7).map { PipelineStage.SwappingFace(it, 7) }, stages.filterIsInstance<PipelineStage.SwappingFace>())
        assertEquals((1..7).map { PipelineStage.BlendingFace(it, 7) }, stages.filterIsInstance<PipelineStage.BlendingFace>())
        assertTrue(stages.contains(PipelineStage.Detecting))
        assertTrue(stages.contains(PipelineStage.Saving))
        assertResultMetadata(processed, expectedDetected = 7, expectedSwapped = 7, expectedRejected = 0)
        log(
            "CHARLIE_MULTI sts47_crew detected=${processed.facesDetected} swapped=${processed.facesSwapped} " +
                "rejected=${processed.facesRejected} totalMs=$totalMs pssBefore=$pssBefore pssAfter=$pssAfter " +
                "resultId=${processed.resultId.value} resultBytes=${resultFile.length()} " +
                "resultSha256=${sha256(resultFile)} stages=${stages.joinToString(",")}",
        )
    }

    @Test
    fun charlieKirkRejectsStrongProfileTargetWithoutSaving() = runBlocking {
        requireCharlieBetaBundle()
        val path = "private-bundle/test/bigfoot_profile.jpg"
        assumeTrue("Missing private test asset $path", assetExists(path))
        val photo = prepared("bigfoot_profile.jpg")
        val before = resultFileCount()
        val result = container().localPhotoProcessor.process(photo, "kirk")
        assertTrue("Strong profile should be rejected, got $result", result is LocalProcessingResult.Failure)
        val error = (result as LocalProcessingResult.Failure).error
        assertTrue("Expected NoUsableFace, got $error", error is LocalProcessingError.NoUsableFace)
        assertEquals(listOf("STRONG_PROFILE"), (error as LocalProcessingError.NoUsableFace).reasons)
        assertEquals(before, resultFileCount())
        assertTrue("Unexpected temp result files: ${tempResultFiles()}", tempResultFiles().isEmpty())
        log("CHARLIE_STRONG_PROFILE rejected error=$error savedDelta=${resultFileCount() - before}")
    }

    @Test
    fun unavailableEffectReturnsTypedErrorAndDoesNotSave() = runBlocking {
        val state = requireCharlieBetaBundle()
        val disabledId = state.options.firstOrNull { !it.isAvailable }?.effect?.id ?: "not_an_effect"
        val photo = prepared("williams_target.jpg")
        val before = resultFileCount()
        val result = container().localPhotoProcessor.process(photo, disabledId)
        assertTrue("Expected failure for disabled effect, got $result", result is LocalProcessingResult.Failure)
        assertEquals(
            LocalProcessingError.EffectUnavailable,
            (result as LocalProcessingResult.Failure).error,
        )
        assertEquals(before, resultFileCount())
        assertTrue("Unexpected temp result files: ${tempResultFiles()}", tempResultFiles().isEmpty())
    }

    @Test
    fun missingPreparedPhotoReturnsTypedErrorAndDoesNotSave() = runBlocking {
        requireCharlieBetaBundle()
        val missing = File(context.cacheDir, "phase531-missing-${System.nanoTime()}.jpg")
        val photo = PreparedPhoto(
            draft = PhotoDraft("missing.jpg", "image/jpeg", 0),
            localPath = missing.absolutePath,
            widthPx = 100,
            heightPx = 100,
        )
        val before = resultFileCount()
        val result = container().localPhotoProcessor.process(photo, "kirk")
        assertTrue("Expected failure for missing photo, got $result", result is LocalProcessingResult.Failure)
        val error = (result as LocalProcessingResult.Failure).error
        assertTrue("Expected InvalidInput, got $error", error is LocalProcessingError.InvalidInput)
        assertEquals(before, resultFileCount())
        assertTrue("Unexpected temp result files: ${tempResultFiles()}", tempResultFiles().isEmpty())
        log("CHARLIE_MISSING_INPUT error=$error savedDelta=${resultFileCount() - before}")
    }

    @Test
    fun cancellationBeforeSwapReturnsNoResultAndSavesNothing() = runBlocking {
        requireCharlieBetaBundle()
        val photo = prepared("williams_target.jpg")
        val before = resultFileCount()
        var cancelled = false
        val stages = ArrayList<PipelineStage>()
        var job: Job? = null
        job = launch(Dispatchers.Default, start = CoroutineStart.LAZY) {
            try {
                container().localPhotoProcessor.process(photo, "kirk") { stage ->
                    stages.add(stage)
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
        assertTrue("Expected cancellation at swap stage, stages=$stages", stages.any { it is PipelineStage.SwappingFace })
        assertFalse("Saving must not run after cancellation", stages.contains(PipelineStage.Saving))
        assertEquals(before, resultFileCount())
        assertTrue("Unexpected temp result files: ${tempResultFiles()}", tempResultFiles().isEmpty())
        log("CHARLIE_CANCEL cancelled=true stages=$stages savedDelta=${resultFileCount() - before}")
    }

    @Test
    fun charlieKirkRepeatedSingleFaceRunsStayStableAndCleanupDeletesResults() = runBlocking {
        requireCharlieBetaBundle()
        val photo = prepared("williams_target.jpg")
        val pssStart = Debug.getPss()
        val latencies = ArrayList<Long>()
        val pssValues = ArrayList<Long>()
        val resultIds = ArrayList<String>()
        val retained = ArrayList<com.ghostalex07.kirkify.domain.processing.ProcessedPhoto>()
        repeat(3) { run ->
            val started = System.nanoTime()
            val result = container().localPhotoProcessor.process(photo, "kirk")
            val elapsedMs = (System.nanoTime() - started) / 1_000_000L
            val pss = Debug.getPss()
            assertTrue("Repeat run $run failed: $result", result is LocalProcessingResult.Success)
            val processed = (result as LocalProcessingResult.Success).value
            assertEquals("kirk", processed.effectId)
            assertFalse(processed.isTestOnly)
            assertEquals(1, processed.facesDetected)
            assertEquals(1, processed.facesSwapped)
            assertEquals(0, processed.facesRejected)
            assertResultMetadata(processed, expectedDetected = 1, expectedSwapped = 1, expectedRejected = 0)
            latencies += elapsedMs
            pssValues += pss
            resultIds += processed.resultId.value
            retained += processed
        }
        retained.forEach { processed ->
            container().resultStore.delete(processed.resultId)
            assertFalse(File(processed.localPath).exists())
            assertFalse(File(File(context.filesDir, "results"), "${processed.resultId.value}.json").exists())
        }
        assertTrue("Unexpected temp result files: ${tempResultFiles()}", tempResultFiles().isEmpty())
        log(
            "CHARLIE_REPEAT runs=${latencies.size} totalMs=${latencies.joinToString(",")} " +
                "pssStart=$pssStart pssAfter=${pssValues.joinToString(",")} " +
                "resultIds=${resultIds.joinToString(",")} cleanupDeleted=true",
        )
    }
}
