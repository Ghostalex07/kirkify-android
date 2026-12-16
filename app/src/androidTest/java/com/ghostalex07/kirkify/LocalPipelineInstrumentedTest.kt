package com.ghostalex07.kirkify

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import android.os.Debug
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.ghostalex07.kirkify.core.face.InsightFaceAlignmentEngine
import com.ghostalex07.kirkify.core.inference.AndroidBundleAssetSource
import com.ghostalex07.kirkify.core.inference.LocalInferenceRuntime
import com.ghostalex07.kirkify.core.inference.PrivateBundleModelRepository
import com.ghostalex07.kirkify.core.inference.ScrfdFaceDetectionEngine
import com.ghostalex07.kirkify.domain.model.PhotoDraft
import com.ghostalex07.kirkify.domain.photo.PreparedPhoto
import com.ghostalex07.kirkify.domain.processing.ArgbImage
import com.ghostalex07.kirkify.domain.processing.EffectAvailability
import com.ghostalex07.kirkify.domain.processing.LocalProcessingError
import com.ghostalex07.kirkify.domain.processing.LocalProcessingResult
import com.ghostalex07.kirkify.domain.processing.PipelineStage
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Requires a local private bundle (kirkifyPrivateBundleDir); skipped in weight-free CI. */
@RunWith(AndroidJUnit4::class)
class LocalPipelineInstrumentedTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context: Context = instrumentation.targetContext
    private val tag = "Phase53Pipeline"

    private fun log(message: String) {
        Log.i(tag, message)
    }

    private fun requirePrivateBundle() {
        assumeTrue("Private bundle not bundled in this build", BuildConfig.PRIVATE_BUNDLE_BUNDLED)
    }

    private fun assetExists(assetPath: String): Boolean = runCatching {
        context.assets.open(assetPath).close()
    }.isSuccess

    private fun loadAssetArgb(assetPath: String): ArgbImage {
        val options = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ARGB_8888 }
        val bitmap = context.assets.open(assetPath).use { BitmapFactory.decodeStream(it, null, options) }
            ?: error("Could not decode $assetPath")
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        val result = ArgbImage(bitmap.width, bitmap.height, pixels)
        bitmap.recycle()
        return result
    }

    private fun newScrfdRuntime(): Pair<PrivateBundleModelRepository, LocalInferenceRuntime> {
        val repository = PrivateBundleModelRepository(
            assetSource = AndroidBundleAssetSource(context.assets),
            modelsDir = File(context.filesDir, "models"),
            bundled = BuildConfig.PRIVATE_BUNDLE_BUNDLED,
            expectedManifestSha256 = BuildConfig.PRIVATE_BUNDLE_MANIFEST_SHA256,
            expectedBundleVersion = BuildConfig.PRIVATE_BUNDLE_VERSION,
        )
        return repository to LocalInferenceRuntime(repository)
    }

    @Test
    fun scrfdMatchesKnownReferenceCountsAcrossAuthorizedImagesAndResolutions() = runBlocking {
        requirePrivateBundle()
        val (_, runtime) = newScrfdRuntime()
        try {
            val cases = listOf(
                Triple("aldrin_b.jpg", 640, 0),
                Triple("jemison_a.jpg", 640, 1),
                Triple("sts47_crew.jpg", 640, 7),
                Triple("bigfoot_profile.jpg", 320, 0),
                Triple("bigfoot_profile.jpg", 480, 1),
                Triple("bigfoot_profile.jpg", 640, 1),
                Triple("bigfoot_profile.jpg", 960, 0),
                Triple("jemison_small.jpg", 640, 1),
                Triple("jemison_tiny.jpg", 640, 1),
                Triple("jemison_border_left.jpg", 640, 1),
                Triple("williams_mask_occlusion.jpg", 640, 1),
                Triple("williams_hand_occlusion.jpg", 640, 1),
                Triple("williams_rot_p45.jpg", 640, 1),
                Triple("two_faces_authorized.jpg", 640, 2),
            )
            for ((file, inputSize, expectedCount) in cases) {
                val path = "private-bundle/test/$file"
                assumeTrue("Missing private test asset $path", assetExists(path))
                val image = loadAssetArgb(path)
                val detector = ScrfdFaceDetectionEngine(runtime, inputSize = inputSize)
                val started = System.nanoTime()
                val result = detector.detect(image)
                val elapsedMs = (System.nanoTime() - started) / 1_000_000L
                assertTrue("Detection failed for $file@$inputSize: $result", result is LocalProcessingResult.Success)
                val faces = (result as LocalProcessingResult.Success).value
                assertEquals(
                    "Count mismatch for $file@$inputSize scores=${faces.map { it.score }}",
                    expectedCount,
                    faces.size,
                )
                assertTrue(faces.all { it.score.isFinite() && it.score in 0f..1f })
                if (file == "jemison_a.jpg" && inputSize == 640) {
                    assertTrue("Frontal score out of expected range: ${faces[0].score}", faces[0].score in 0.70f..0.95f)
                }
                log(
                    "SCRFD $file@$inputSize expected=$expectedCount actual=${faces.size} " +
                        "scores=${faces.map { "%.3f".format(it.score) }} ms=$elapsedMs",
                )
            }
        } finally {
            runtime.close()
        }
    }

    @Test
    fun alignmentMatchesExpectedTemplateAndGeometryForAuthorizedImages() = runBlocking {
        requirePrivateBundle()
        val (_, runtime) = newScrfdRuntime()
        try {
            val detector = ScrfdFaceDetectionEngine(runtime, inputSize = 640)
            val alignment = InsightFaceAlignmentEngine()
            val cases = listOf(
                Triple("jemison_a.jpg", 2, false),
                Triple("bigfoot_profile.jpg", 4, true),
                Triple("williams_rot_p45.jpg", 2, false),
            )
            for ((file, expectedPose, expectStrongProfile) in cases) {
                val path = "private-bundle/test/$file"
                assumeTrue("Missing private test asset $path", assetExists(path))
                val image = loadAssetArgb(path)
                val faces = (detector.detect(image) as LocalProcessingResult.Success).value
                assertTrue("Expected a face in $file", faces.isNotEmpty())
                val alignedResult = alignment.align(image, faces[0])
                assertTrue("Alignment failed for $file: $alignedResult", alignedResult is LocalProcessingResult.Success)
                val aligned = (alignedResult as LocalProcessingResult.Success).value
                assertEquals("Template mismatch for $file", expectedPose, aligned.templateIndex)
                assertEquals(224 * 224 * 3, aligned.crop224Rgb.size)
                assertEquals(256 * 256 * 3, aligned.target256Rgb.size)
                assertTrue(aligned.eyeDistancePx > 0f)
                assertTrue(aligned.insideImageFraction in 0f..1f)
                assertTrue(aligned.mappedBox.x1 >= 0f && aligned.mappedBox.y2 <= 224f)
                assertTrue(aligned.mappedLandmarks[0].x < aligned.mappedLandmarks[1].x)
                if (expectStrongProfile) assertTrue(aligned.templateIndex in setOf(0, 4))
                log(
                    "ALIGN $file template=${aligned.templateIndex} error=${aligned.alignmentErrorSum} " +
                        "eyeDist=${aligned.eyeDistancePx} inside=${aligned.insideImageFraction}",
                )
            }
        } finally {
            runtime.close()
        }
    }

    private fun copyAssetToCache(file: String): File {
        val out = File(context.cacheDir, "phase53-test-$file")
        context.assets.open("private-bundle/test/$file").use { input ->
            out.outputStream().use { output -> input.copyTo(output) }
        }
        return out
    }

    @Test
    fun fullPipelineEndToEndOnAuthorizedPhotoWithTestFixture() = runBlocking {
        requirePrivateBundle()
        val path = "private-bundle/test/williams_target.jpg"
        assumeTrue("Missing private test asset $path", assetExists(path))
        val container = (context.applicationContext as KirkifyApplication).container
        val stateResult = container.effectRepository.state()
        assertTrue("Effect repository failed: $stateResult", stateResult is LocalProcessingResult.Success)
        val state = (stateResult as LocalProcessingResult.Success).value
        val fixture = state.testFixture
        assumeTrue("Test-only fixture must be present in private test bundle", fixture != null)
        fixture!!
        assertEquals(13, state.options.size)
        assertTrue(state.options.all { it.availability == EffectAvailability.PendingResources })
        assertFalse(state.options.any { it.isAvailable })
        assertEquals("test_only_fixture", fixture.effect.id)
        assertEquals(EffectAvailability.AvailableTestOnly, fixture.availability)
        assertTrue(fixture.isTestOnly)
        assertFalse(com.ghostalex07.kirkify.domain.model.EffectCatalog.all.any { it.id == fixture.effect.id })

        val cached = copyAssetToCache("williams_target.jpg")
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(cached.absolutePath, bounds)
        val photo = PreparedPhoto(
            draft = PhotoDraft("williams_target.jpg", "image/jpeg", cached.length()),
            localPath = cached.absolutePath,
            widthPx = bounds.outWidth,
            heightPx = bounds.outHeight,
        )
        val pssBefore = Debug.getPss()
        val stages = ArrayList<PipelineStage>()
        val started = System.nanoTime()
        val result = container.localPhotoProcessor.process(photo, "test_only_fixture") { stages.add(it) }
        val totalMs = (System.nanoTime() - started) / 1_000_000L
        val pssAfter = Debug.getPss()
        log(
            "PIPELINE device=${Build.MANUFACTURER} ${Build.MODEL} sdk=${Build.VERSION.SDK_INT} " +
                "abi=${Build.SUPPORTED_ABIS.joinToString(",")} totalMs=$totalMs pssBefore=$pssBefore " +
                "pssAfter=$pssAfter stages=${stages.joinToString(",")}",
        )
        assertTrue("Full pipeline failed: $result", result is LocalProcessingResult.Success)
        val processed = (result as LocalProcessingResult.Success).value
        assertEquals("test_only_fixture", processed.effectId)
        assertEquals(1, processed.facesDetected)
        assertEquals(1, processed.facesSwapped)
        assertEquals(0, processed.facesRejected)
        assertTrue(processed.isTestOnly)
        assertEquals(photo.widthPx, processed.width)
        assertEquals(photo.heightPx, processed.height)
        val resultFile = File(processed.localPath)
        assertTrue(resultFile.isFile)
        assertTrue(resultFile.length() > 0)
        assertTrue(stages.contains(PipelineStage.Detecting))
        assertTrue(stages.any { it is PipelineStage.SwappingFace })
        assertTrue(stages.any { it is PipelineStage.BlendingFace })
        assertTrue(stages.contains(PipelineStage.Saving))
        val resultBitmap = BitmapFactory.decodeFile(resultFile.absolutePath)
        assertNotNull(resultBitmap)
        assertEquals(processed.width, resultBitmap!!.width)
        assertEquals(processed.height, resultBitmap.height)
        resultBitmap.recycle()
        val export = container.resultExporter.exportToGallery(processed)
        assertTrue("Local export failed: $export", export is LocalProcessingResult.Success)
        val exportedLocation = (export as LocalProcessingResult.Success).value
        log(
            "PIPELINE_RESULT effect=${processed.effectId} isTestOnly=${processed.isTestOnly} " +
                "faces=${processed.facesDetected}/${processed.facesSwapped}/${processed.facesRejected} " +
                "resultBytes=${resultFile.length()} exportedTo=$exportedLocation",
        )
    }

    @Test
    fun multiFacePipelineProcessesAllAuthorizedGroupFacesWithOneSession() = runBlocking {
        requirePrivateBundle()
        val path = "private-bundle/test/sts47_crew.jpg"
        assumeTrue("Missing private test asset $path", assetExists(path))
        val container = (context.applicationContext as KirkifyApplication).container
        val stateResult = container.effectRepository.state()
        assumeTrue(
            "Test-only fixture must be present in private test bundle",
            stateResult is LocalProcessingResult.Success && stateResult.value.testFixture != null,
        )
        val cached = copyAssetToCache("sts47_crew.jpg")
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(cached.absolutePath, bounds)
        val photo = PreparedPhoto(
            draft = PhotoDraft("sts47_crew.jpg", "image/jpeg", cached.length()),
            localPath = cached.absolutePath,
            widthPx = bounds.outWidth,
            heightPx = bounds.outHeight,
        )
        val started = System.nanoTime()
        val result = container.localPhotoProcessor.process(photo, "test_only_fixture")
        val elapsedMs = (System.nanoTime() - started) / 1_000_000L
        assertTrue("Multi-face pipeline failed: $result", result is LocalProcessingResult.Success)
        val processed = (result as LocalProcessingResult.Success).value
        assertEquals(7, processed.facesDetected)
        assertEquals(7, processed.facesSwapped)
        assertEquals(0, processed.facesRejected)
        assertTrue(processed.isTestOnly)
        assertTrue(File(processed.localPath).isFile)
        log(
            "PIPELINE_MULTI sts47_crew detected=${processed.facesDetected} swapped=${processed.facesSwapped} " +
                "rejected=${processed.facesRejected} totalMs=$elapsedMs",
        )
    }

    @Test
    fun strongProfileTargetIsRejectedWithoutSavingInGroupFlow() = runBlocking {
        requirePrivateBundle()
        val path = "private-bundle/test/bigfoot_profile.jpg"
        assumeTrue("Missing private test asset $path", assetExists(path))
        val container = (context.applicationContext as KirkifyApplication).container
        val stateResult = container.effectRepository.state()
        assumeTrue(
            "Test-only fixture must be present in private test bundle",
            stateResult is LocalProcessingResult.Success && stateResult.value.testFixture != null,
        )
        val cached = copyAssetToCache("bigfoot_profile.jpg")
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(cached.absolutePath, bounds)
        val photo = PreparedPhoto(
            draft = PhotoDraft("bigfoot_profile.jpg", "image/jpeg", cached.length()),
            localPath = cached.absolutePath,
            widthPx = bounds.outWidth,
            heightPx = bounds.outHeight,
        )
        val result = container.localPhotoProcessor.process(photo, "test_only_fixture")
        assertTrue("Strong profile should be rejected, got $result", result is LocalProcessingResult.Failure)
        val error = (result as LocalProcessingResult.Failure).error
        assertTrue("Expected NoUsableFace, got $error", error is LocalProcessingError.NoUsableFace)
        assertEquals(listOf("STRONG_PROFILE"), (error as LocalProcessingError.NoUsableFace).reasons)
    }
}
