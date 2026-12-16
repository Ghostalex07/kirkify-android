package com.ghostalex07.kirkify

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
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
import java.io.FileOutputStream
import java.security.MessageDigest
import kotlin.math.roundToInt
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
 * Phase 5.6 extended QA across every enabled effect and multiple authorized
 * target types, plus strong-profile/no-face/cancellation/mixed-face cases.
 * Requires the private Phase 5.5+ validation bundle; skipped in CI builds.
 */
@RunWith(AndroidJUnit4::class)
class Phase56ExtendedQaInstrumentedTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context: Context = instrumentation.targetContext
    private val tag = "Phase56QA"

    private fun log(message: String) = Log.i(tag, message)

    private fun container() = (context.applicationContext as KirkifyApplication).container

    private suspend fun requireBundle(): com.ghostalex07.kirkify.domain.processing.EffectCatalogState {
        assumeTrue("Private bundle not bundled in this build", BuildConfig.PRIVATE_BUNDLE_BUNDLED)
        val result = container().effectRepository.state()
        assertTrue("Effect repository failed: $result", result is LocalProcessingResult.Success)
        val state = (result as LocalProcessingResult.Success).value
        assumeTrue("Not a Phase 5.5+ all-effects bundle", state.find("kirk")?.availability == EffectAvailability.AvailablePrivate)
        return state
    }

    private fun prepared(file: String): PreparedPhoto {
        val out = File(context.cacheDir, "phase56-$file")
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

    private fun resultFileCount(): Int =
        File(context.filesDir, "results").listFiles()?.count { it.isFile && it.name.endsWith(".jpg") } ?: 0

    private fun tempResultFiles(): List<String> =
        File(context.filesDir, "results").listFiles()
            ?.filter { it.isFile && it.name.endsWith(".tmp") }
            ?.map { it.name }
            .orEmpty()

    private data class ProcessedOutcome(
        val resultId: String,
        val sha256: String,
        val bytes: Long,
        val totalMs: Long,
        val pssAfter: Long,
        val warnings: List<String>,
    )

    private suspend fun processAndVerify(
        effectId: String,
        photo: PreparedPhoto,
        targetLabel: String,
        expectedDetected: Int,
        expectedSwapped: Int,
        expectedRejected: Int,
        runLabel: String = "1",
        expectedRejectionReason: String? = null,
    ): ProcessedOutcome {
        val stages = ArrayList<PipelineStage>()
        val pssBefore = Debug.getPss()
        val started = System.nanoTime()
        val result = container().localPhotoProcessor.process(photo, effectId) { stages.add(it) }
        val totalMs = (System.nanoTime() - started) / 1_000_000L
        val pssAfter = Debug.getPss()
        assertTrue("$effectId/$targetLabel failed: $result", result is LocalProcessingResult.Success)
        val processed = (result as LocalProcessingResult.Success).value
        assertEquals(effectId, processed.effectId)
        assertFalse(processed.isTestOnly)
        assertEquals(expectedDetected, processed.facesDetected)
        assertEquals(expectedSwapped, processed.facesSwapped)
        assertEquals(expectedRejected, processed.facesRejected)
        assertEquals(photo.widthPx, processed.width)
        assertEquals(photo.heightPx, processed.height)
        if (expectedRejectionReason != null) {
            assertEquals(listOf(expectedRejectionReason), processed.rejectionReasons.map { it.name })
        } else {
            assertTrue(processed.rejectionReasons.isEmpty())
        }
        val resultFile = File(processed.localPath)
        assertTrue(resultFile.isFile && resultFile.length() > 0)
        assertTrue(stages.contains(PipelineStage.Detecting))
        if (expectedSwapped > 0) {
            assertEquals((1..expectedSwapped).map { PipelineStage.SwappingFace(it, expectedDetected) },
                stages.filterIsInstance<PipelineStage.SwappingFace>())
            assertEquals((1..expectedSwapped).map { PipelineStage.BlendingFace(it, expectedDetected) },
                stages.filterIsInstance<PipelineStage.BlendingFace>())
            assertTrue(stages.contains(PipelineStage.Saving))
        }
        val metaFile = File(File(context.filesDir, "results"), "${processed.resultId.value}.json")
        assertTrue(metaFile.isFile)
        val meta = JSONObject(metaFile.readText())
        assertEquals(1, meta.getInt("schemaVersion"))
        assertEquals(processed.resultId.value, meta.getString("resultId"))
        assertEquals(effectId, meta.getString("effectId"))
        assertFalse(meta.getBoolean("isTestOnly"))
        assertEquals(processed.width, meta.getInt("width"))
        assertEquals(processed.height, meta.getInt("height"))
        assertEquals(expectedDetected, meta.getInt("facesDetected"))
        assertEquals(expectedSwapped, meta.getInt("facesSwapped"))
        assertEquals(expectedRejected, meta.getInt("facesRejected"))
        assertEquals(resultFile.length(), meta.getLong("sizeBytes"))
        assertEquals(sha256(resultFile), meta.getString("sha256"))
        val warningsJson = meta.getJSONArray("warnings")
        val warnings = (0 until warningsJson.length()).map { warningsJson.getString(it) }
        if (expectedRejectionReason != null) {
            val reasons = meta.getJSONArray("rejectionReasons")
            assertEquals(1, reasons.length())
            assertEquals(expectedRejectionReason, reasons.getString(0))
        } else {
            assertEquals(0, meta.getJSONArray("rejectionReasons").length())
        }
        val bitmap = BitmapFactory.decodeFile(resultFile.absolutePath)
        assertNotNull(bitmap)
        assertEquals(processed.width, bitmap!!.width)
        assertEquals(processed.height, bitmap.height)
        bitmap.recycle()
        val export = container().resultExporter.exportToGallery(processed)
        assertTrue("$effectId/$targetLabel export failed: $export", export is LocalProcessingResult.Success)
        val exported = (export as LocalProcessingResult.Success).value
        assertEquals("Pictures/Kirkify/kirkify-${processed.resultId.value}.jpg", exported)
        assertTrue("Unexpected temp result files: ${tempResultFiles()}", tempResultFiles().isEmpty())
        val sha = sha256(resultFile)
        log(
            "PHASE56_TARGET effect=$effectId target=$targetLabel run=$runLabel device=${Build.MANUFACTURER} ${Build.MODEL} " +
                "sdk=${Build.VERSION.SDK_INT} abi=${Build.SUPPORTED_ABIS.joinToString(",")} " +
                "detected=${processed.facesDetected} swapped=${processed.facesSwapped} rejected=${processed.facesRejected} " +
                "warnings=${warnings.joinToString("|")} totalMs=$totalMs pssBefore=$pssBefore pssAfter=$pssAfter " +
                "resultId=${processed.resultId.value} resultBytes=${resultFile.length()} resultSha256=$sha " +
                "exportedTo=$exported stages=${stages.joinToString(",")}",
        )
        return ProcessedOutcome(processed.resultId.value, sha, resultFile.length(), totalMs, pssAfter, warnings)
    }

    private fun preparedMixedProfileFrontal(): PreparedPhoto {
        val williams = context.assets.open("private-bundle/test/williams_target.jpg").use {
            BitmapFactory.decodeStream(it)
        } ?: error("could not decode williams_target")
        val profile = context.assets.open("private-bundle/test/bigfoot_profile.jpg").use {
            BitmapFactory.decodeStream(it)
        } ?: error("could not decode bigfoot_profile")
        val height = 600
        val wCrop = Bitmap.createBitmap(williams, 300, 200, 380, 500)
        val wWidth = (380f * height / 500f).roundToInt()
        val pWidth = (profile.width * height.toFloat() / profile.height).roundToInt()
        val out = Bitmap.createBitmap(wWidth + pWidth, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(wCrop, Rect(0, 0, wCrop.width, wCrop.height), Rect(0, 0, wWidth, height), paint)
        canvas.drawBitmap(profile, Rect(0, 0, profile.width, profile.height),
            Rect(wWidth, 0, wWidth + pWidth, height), paint)
        val file = File(context.cacheDir, "phase56-mixed-profile-frontal.jpg")
        FileOutputStream(file).use { out.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        val width = out.width
        val h = out.height
        out.recycle()
        wCrop.recycle()
        williams.recycle()
        profile.recycle()
        return PreparedPhoto(
            draft = PhotoDraft(file.name, "image/jpeg", file.length()),
            localPath = file.absolutePath,
            widthPx = width,
            heightPx = h,
        )
    }

    @Test
    fun extendedMatrixAcrossAllEffectsAndAuthorizedTargets() = runBlocking {
        val state = requireBundle()
        val enabled = EffectCatalog.all.map { it.id }.filter { state.find(it)?.isAvailable == true }
        assertEquals("Expected all 13 effects enabled in extended QA bundle", 13, enabled.size)
        val photoCache = HashMap<String, PreparedPhoto>()
        fun photo(target: String): PreparedPhoto = photoCache.getOrPut(target) { prepared(target) }

        val targets = listOf(
            Triple("williams_target.jpg", 1, 1),
            Triple("jemison_a.jpg", 1, 1),
            Triple("two_faces_authorized.jpg", 2, 2),
            Triple("williams_mask_occlusion.jpg", 1, 1),
            Triple("williams_hand_occlusion.jpg", 1, 1),
            Triple("williams_rot_p45.jpg", 1, 1),
            Triple("sts47_crew.jpg", 7, 7),
        )
        val hashesByTarget = LinkedHashMap<String, MutableMap<String, String>>()
        for (effectId in enabled) {
            // repeated processing on the same target for stability/memory observations
            for (run in 1..2) {
                val p = photo("williams_target.jpg")
                val out = processAndVerify(effectId, p, "williams_target.jpg", 1, 1, 0, runLabel = run.toString())
                if (run == 1) {
                    hashesByTarget.getOrPut("williams_target.jpg") { LinkedHashMap() }[effectId] = out.sha256
                }
            }
            for ((target, detected, swapped) in targets.drop(1)) {
                val out = processAndVerify(effectId, photo(target), target, detected, swapped, 0)
                hashesByTarget.getOrPut(target) { LinkedHashMap() }[effectId] = out.sha256
            }
        }
        for ((target, byEffect) in hashesByTarget) {
            assertEquals("Expected all 13 effect outputs for $target", 13, byEffect.size)
            assertEquals("Outputs must be distinct per effect for $target", 13, byEffect.values.toSet().size)
        }
    }

    @Test
    fun strongProfileRejectedForEveryEffectWithoutSavingOrTemp() = runBlocking {
        val state = requireBundle()
        val enabled = EffectCatalog.all.map { it.id }.filter { state.find(it)?.isAvailable == true }
        val photo = prepared("bigfoot_profile.jpg")
        for (effectId in enabled) {
            val before = resultFileCount()
            val result = container().localPhotoProcessor.process(photo, effectId)
            assertTrue("$effectId should reject strong profile: $result", result is LocalProcessingResult.Failure)
            val error = (result as LocalProcessingResult.Failure).error
            assertTrue("Expected NoUsableFace for $effectId, got $error", error is LocalProcessingError.NoUsableFace)
            assertEquals(listOf("STRONG_PROFILE"), (error as LocalProcessingError.NoUsableFace).reasons)
            assertEquals("$effectId strong-profile rejection must not save", before, resultFileCount())
            assertTrue("Unexpected temp result files: ${tempResultFiles()}", tempResultFiles().isEmpty())
            log("PHASE56_STRONG effect=$effectId error=$error savedDelta=0")
        }
    }

    @Test
    fun noFacesDetectedReturnsTypedErrorForEveryEffectWithoutSaving() = runBlocking {
        val state = requireBundle()
        val enabled = EffectCatalog.all.map { it.id }.filter { state.find(it)?.isAvailable == true }
        val photo = prepared("aldrin_b.jpg")
        for (effectId in enabled) {
            val before = resultFileCount()
            val result = container().localPhotoProcessor.process(photo, effectId)
            assertTrue("$effectId should fail no-face target: $result", result is LocalProcessingResult.Failure)
            assertEquals(
                LocalProcessingError.NoFacesDetected,
                (result as LocalProcessingResult.Failure).error,
            )
            assertEquals(before, resultFileCount())
            assertTrue("Unexpected temp result files: ${tempResultFiles()}", tempResultFiles().isEmpty())
            log("PHASE56_NOFACE effect=$effectId error=NoFacesDetected savedDelta=0")
        }
    }

    @Test
    fun cancellationAtSwapForEveryEffectLeavesNoResultOrTemp() = runBlocking {
        val state = requireBundle()
        val enabled = EffectCatalog.all.map { it.id }.filter { state.find(it)?.isAvailable == true }
        val photo = prepared("williams_target.jpg")
        for (effectId in enabled) {
            val before = resultFileCount()
            var cancelled = false
            val stages = ArrayList<PipelineStage>()
            var job: Job? = null
            job = launch(Dispatchers.Default, start = CoroutineStart.LAZY) {
                try {
                    container().localPhotoProcessor.process(photo, effectId) { stage ->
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
            assertTrue("$effectId pipeline should be cancelled", cancelled)
            assertTrue(job.isCancelled)
            assertTrue("Expected cancellation at swap for $effectId, stages=$stages",
                stages.any { it is PipelineStage.SwappingFace })
            assertFalse("Saving must not run after cancellation for $effectId", stages.contains(PipelineStage.Saving))
            assertEquals("$effectId cancellation must not save", before, resultFileCount())
            assertTrue("Unexpected temp result files: ${tempResultFiles()}", tempResultFiles().isEmpty())
            log("PHASE56_CANCEL effect=$effectId cancelled=true stages=$stages savedDelta=0")
        }
    }

    @Test
    fun mixedProfileAndFrontalTargetSwapsOnlyAcceptedFaceForEveryEffect() = runBlocking {
        val state = requireBundle()
        val enabled = EffectCatalog.all.map { it.id }.filter { state.find(it)?.isAvailable == true }
        val photo = preparedMixedProfileFrontal()
        for (effectId in enabled) {
            processAndVerify(
                effectId = effectId,
                photo = photo,
                targetLabel = "derived_mixed_profile_frontal",
                expectedDetected = 2,
                expectedSwapped = 1,
                expectedRejected = 1,
                expectedRejectionReason = "STRONG_PROFILE",
            )
        }
    }

    @Test
    fun smallTinyAndBorderTargetsProcessWithPolicyBehaviorRecorded() = runBlocking {
        val state = requireBundle()
        assumeTrue("kirk must be enabled", state.find("kirk")?.isAvailable == true)
        for (target in listOf("jemison_small.jpg", "jemison_tiny.jpg", "jemison_border_left.jpg")) {
            val photo = prepared(target)
            // These targets are pose 2 and default numeric warning thresholds are uncalibrated/null,
            // so warnings may legitimately be empty; assert success, metadata, export and log warnings.
            val result = container().localPhotoProcessor.process(photo, "kirk")
            assertTrue("$target pipeline failed: $result", result is LocalProcessingResult.Success)
            val processed = (result as LocalProcessingResult.Success).value
            assertEquals("kirk", processed.effectId)
            assertEquals(1, processed.facesDetected)
            assertEquals(1, processed.facesSwapped)
            assertEquals(0, processed.facesRejected)
            val metaFile = File(File(context.filesDir, "results"), "${processed.resultId.value}.json")
            val meta = JSONObject(metaFile.readText())
            val warnings = meta.getJSONArray("warnings")
            val warningList = (0 until warnings.length()).map { warnings.getString(it) }
            val export = container().resultExporter.exportToGallery(processed)
            assertTrue("$target export failed: $export", export is LocalProcessingResult.Success)
            log("PHASE56_EDGE target=$target effect=kirk detected=1 swapped=1 rejected=0 warnings=${warningList.joinToString("|")} resultId=${processed.resultId.value} exportedTo=${(export as LocalProcessingResult.Success).value}")
        }
    }
}
