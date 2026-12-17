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
 * Phase 5.5 private-bundle validation: all validated effects are enabled with
 * separate embedding ranges, no test fixture, and real full-model processing
 * across every enabled effect producing distinct outputs.
 */
@RunWith(AndroidJUnit4::class)
class Phase55AllEffectsInstrumentedTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context: Context = instrumentation.targetContext
    private val tag = "Phase55Effects"

    private val expectedCounts = linkedMapOf(
        "kirk" to 3,
        "beast" to 3,
        "tamames" to 1,
        "speed" to 3,
        "willyrex" to 5,
        "netanyahu" to 3,
        "vegeta777" to 1,
        "vinicius" to 2,
        "yamal" to 1,
        "rosalia" to 1,
        "elonmusk" to 1,
        "rubius" to 1,
        "listo" to 1,
    )

    private fun log(message: String) = Log.i(tag, message)

    private fun container() = (context.applicationContext as KirkifyApplication).container

    private fun requireBundleState(): com.ghostalex07.kirkify.domain.processing.EffectCatalogState = runBlocking {
        assumeTrue("Private bundle not bundled in this build", BuildConfig.PRIVATE_BUNDLE_BUNDLED)
        val result = container().effectRepository.state()
        assertTrue("Effect repository failed: $result", result is LocalProcessingResult.Success)
        val state = (result as LocalProcessingResult.Success).value
        assumeTrue("Not a Phase 5.5 candidate bundle", state.find("kirk")?.availability == EffectAvailability.AvailablePrivate)
        state
    }

    private fun prepared(file: String): PreparedPhoto {
        val out = File(context.cacheDir, "phase55-$file")
        context.assets.open("private-bundle/test/$file").use { input ->
            out.outputStream().use { output -> input.copyTo(output) }
        }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(out.absolutePath, bounds)
        return PreparedPhoto(
            draft = PhotoDraft(file, "image/jpeg", out.length()),
            localPath = out.absolutePath,
            widthPx = bounds.outWidth,
            heightPx = bounds.outHeight,
        )
    }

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

    private fun tempResultFiles(): List<String> =
        File(context.filesDir, "results").listFiles()
            ?.filter { it.isFile && it.name.endsWith(".tmp") }
            ?.map { it.name }
            .orEmpty()

    @Test
    fun phase55BundleEnablesExpectedEffectsWithSeparateEmbeddingsAndNoFixture() = runBlocking {
        val state = requireBundleState()
        assertEquals(13, state.options.size)
        assertEquals(EffectCatalog.all.map { it.id }, state.options.map { it.effect.id })
        assertNull(state.testFixture)
        assertFalse(state.options.any { it.isTestOnly })
        val deterministicMeanRawBundle = state.options.all { it.embeddingCount == 1 }
        for ((id, legacyCount) in expectedCounts) {
            val option = state.find(id)!!
            val count = if (deterministicMeanRawBundle) 1 else legacyCount
            assertEquals("Availability for $id", EffectAvailability.AvailablePrivate, option.availability)
            assertEquals("Embedding count for $id", count, option.embeddingCount)
            assertTrue("Provenance missing for $id", !option.provenance.isNullOrBlank())
            if (deterministicMeanRawBundle) {
                assertTrue(
                    "Deterministic mean_raw provenance missing for $id",
                    option.provenance?.contains("mean_raw") == true,
                )
            }
            val setResult = container().effectRepository.embeddingsFor(id)
            assertTrue("Embeddings failed for $id: $setResult", setResult is LocalProcessingResult.Success)
            val set = (setResult as LocalProcessingResult.Success).value
            assertEquals(id, set.effectId)
            assertEquals(count, set.embeddings.size)
            assertFalse(set.isTestOnly)
            set.embeddings.forEach { emb ->
                assertEquals(512, emb.values.size)
                assertTrue(emb.values.all { it.isFinite() })
                val norm = kotlin.math.sqrt(emb.values.fold(0.0) { acc, v -> acc + v.toDouble() * v })
                assertTrue("Unexpected $id embedding norm $norm", norm in 5.0..50.0)
            }
        }
        val firstVectors = expectedCounts.keys.map { id ->
            val set = (container().effectRepository.embeddingsFor(id) as LocalProcessingResult.Success).value
            id to set.embeddings[0].values
        }
        for (i in firstVectors.indices) {
            for (j in i + 1 until firstVectors.size) {
                assertFalse(
                    "${firstVectors[i].first} must not reuse ${firstVectors[j].first} embedding",
                    firstVectors[i].second.contentEquals(firstVectors[j].second),
                )
            }
        }
        val unknown = container().effectRepository.embeddingsFor("not_an_effect")
        assertTrue(unknown is LocalProcessingResult.Failure)
        assertEquals(
            LocalProcessingError.EffectUnavailable,
            (unknown as LocalProcessingResult.Failure).error,
        )
    }

    @Test
    fun everyEnabledEffectProcessesAuthorizedSingleFaceAndExportsDistinctOutput() = runBlocking {
        val state = requireBundleState()
        val enabled = expectedCounts.keys.filter { state.find(it)?.isAvailable == true }
        val photo = prepared("williams_target.jpg")
        val outputHashes = LinkedHashMap<String, String>()
        for (effectId in enabled) {
            val pssBefore = Debug.getPss()
            val stages = ArrayList<PipelineStage>()
            val started = System.nanoTime()
            val result = container().localPhotoProcessor.process(photo, effectId) { stages.add(it) }
            val totalMs = (System.nanoTime() - started) / 1_000_000L
            val pssAfter = Debug.getPss()
            assertTrue("$effectId pipeline failed: $result", result is LocalProcessingResult.Success)
            val processed = (result as LocalProcessingResult.Success).value
            assertEquals(effectId, processed.effectId)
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
            val metaFile = File(File(context.filesDir, "results"), "${processed.resultId.value}.json")
            assertTrue(metaFile.isFile)
            val meta = JSONObject(metaFile.readText())
            assertEquals(effectId, meta.getString("effectId"))
            assertFalse(meta.getBoolean("isTestOnly"))
            assertEquals(1, meta.getInt("facesDetected"))
            assertEquals(1, meta.getInt("facesSwapped"))
            assertEquals(0, meta.getInt("facesRejected"))
            assertEquals(resultFile.length(), meta.getLong("sizeBytes"))
            assertEquals(sha256(resultFile), meta.getString("sha256"))
            val bitmap = BitmapFactory.decodeFile(resultFile.absolutePath)
            assertNotNull(bitmap)
            assertEquals(processed.width, bitmap!!.width)
            assertEquals(processed.height, bitmap.height)
            bitmap.recycle()
            val export = container().resultExporter.exportToGallery(processed)
            assertTrue("$effectId export failed: $export", export is LocalProcessingResult.Success)
            val exported = (export as LocalProcessingResult.Success).value
            assertEquals("Pictures/Kirkify/kirkify-${processed.resultId.value}.jpg", exported)
            val sha = sha256(resultFile)
            outputHashes[effectId] = sha
            log(
                "PHASE55_EFFECT effect=$effectId device=${Build.MANUFACTURER} ${Build.MODEL} sdk=${Build.VERSION.SDK_INT} " +
                    "abi=${Build.SUPPORTED_ABIS.joinToString(",")} totalMs=$totalMs pssBefore=$pssBefore pssAfter=$pssAfter " +
                    "resultId=${processed.resultId.value} resultBytes=${resultFile.length()} resultSha256=$sha " +
                    "exportedTo=$exported stages=${stages.joinToString(",")}",
            )
        }
        assertEquals(enabled.size, outputHashes.size)
        assertEquals(
            "Every enabled effect must produce a distinct output image",
            enabled.size,
            outputHashes.values.toSet().size,
        )
        assertTrue("Unexpected temp result files: ${tempResultFiles()}", tempResultFiles().isEmpty())
    }
}
