package com.ghostalex07.kirkify.core.face

import com.ghostalex07.kirkify.domain.processing.AffineTransform
import com.ghostalex07.kirkify.domain.processing.AlignedFace
import com.ghostalex07.kirkify.domain.processing.ArgbImage
import com.ghostalex07.kirkify.domain.processing.BlendConfig
import com.ghostalex07.kirkify.domain.processing.DetectedFace
import com.ghostalex07.kirkify.domain.processing.FaceBox
import com.ghostalex07.kirkify.domain.processing.GeneratedFace256
import com.ghostalex07.kirkify.domain.processing.LocalPoint
import com.ghostalex07.kirkify.domain.processing.LocalProcessingError
import com.ghostalex07.kirkify.domain.processing.LocalProcessingResult
import kotlin.math.abs
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FaceGeometryAndBlendTest {
    private data class GoldenCase(
        val name: String,
        val h: Int,
        val w: Int,
        val kps: List<LocalPoint>,
        val pose: Int,
        val matrix: AffineTransform,
        val eyeDistance: Float,
    )

    private fun loadGolden(): List<GoldenCase> {
        val text = javaClass.classLoader!!.getResourceAsStream("fixtures/alignment_golden.json")!!
            .bufferedReader().use { it.readText() }
        val root = Json.parseToJsonElement(text).jsonObject
        return root["cases"]!!.jsonArray.map { element ->
            val obj = element.jsonObject
            val shape = obj["imageShape"]!!.jsonArray.map { it.jsonPrimitive.content.toInt() }
            val kps = obj["kps"]!!.jsonArray.map { p ->
                val a = p.jsonArray
                LocalPoint(a[0].jsonPrimitive.content.toFloat(), a[1].jsonPrimitive.content.toFloat())
            }
            val m = obj["expectedMatrixM224"]!!.jsonArray
            val matrix = AffineTransform(
                m[0].jsonArray[0].jsonPrimitive.content.toFloat(),
                m[0].jsonArray[1].jsonPrimitive.content.toFloat(),
                m[0].jsonArray[2].jsonPrimitive.content.toFloat(),
                m[1].jsonArray[0].jsonPrimitive.content.toFloat(),
                m[1].jsonArray[1].jsonPrimitive.content.toFloat(),
                m[1].jsonArray[2].jsonPrimitive.content.toFloat(),
            )
            GoldenCase(
                name = obj["name"]!!.jsonPrimitive.content,
                h = shape[0], w = shape[1], kps = kps,
                pose = obj["expectedTemplate"]!!.jsonPrimitive.content.toInt(),
                matrix = matrix,
                eyeDistance = obj["expectedEyeDistancePx"]!!.jsonPrimitive.content.toFloat(),
            )
        }
    }

    private fun syntheticImage(width: Int, height: Int): ArgbImage {
        val pixels = IntArray(width * height) { i ->
            val x = i % width
            val y = i / width
            val r = (x * 255 / width) and 0xFF
            val g = (y * 255 / height) and 0xFF
            val b = 128
            (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        }
        return ArgbImage(width, height, pixels)
    }

    @Test
    fun `golden alignment templates and matrices match Phase 5_2_2B references`() {
        val golden = loadGolden()
        assertTrue(golden.size >= 6)
        for (case in golden) {
            val fit = FaceGeometry.bestTemplate(case.kps)
            assertNotNull("No fit for ${case.name}", fit)
            fit!!
            assertEquals("Template mismatch for ${case.name}", case.pose, fit.templateIndex)
            assertEquals("M a ${case.name}", case.matrix.a, fit.matrix.a, 5e-3f)
            assertEquals("M b ${case.name}", case.matrix.b, fit.matrix.b, 5e-3f)
            assertEquals("M c ${case.name}", case.matrix.c, fit.matrix.c, 0.05f)
            assertEquals("M d ${case.name}", case.matrix.d, fit.matrix.d, 5e-3f)
            assertEquals("M e ${case.name}", case.matrix.e, fit.matrix.e, 5e-3f)
            assertEquals("M f ${case.name}", case.matrix.f, fit.matrix.f, 0.05f)
            val inverse = fit.matrix.invertOrNull()
            assertNotNull(inverse)
            val sample = LocalPoint(123.4f, 567.8f)
            val round = inverse!!.map(fit.matrix.map(sample))
            assertEquals(sample.x, round.x, 1e-2f)
            assertEquals(sample.y, round.y, 1e-2f)
        }
    }

    @Test
    fun `alignment engine produces expected 224 and 256 RGB crops and preserves no-mirror orientation`() {
        val golden = loadGolden().first { it.name == "jemison_a" }
        val engine = InsightFaceAlignmentEngine()
        val image = syntheticImage(golden.w, golden.h)
        val face = DetectedFace(
            box = FaceBox(400f, 180f, 700f, 600f),
            score = 0.8f,
            landmarks = golden.kps,
        )
        val result = engine.align(image, face)
        assertTrue("alignment failed: $result", result is LocalProcessingResult.Success)
        val aligned = (result as LocalProcessingResult.Success).value
        assertEquals(golden.pose, aligned.templateIndex)
        assertEquals(224 * 224 * 3, aligned.crop224Rgb.size)
        assertEquals(256 * 256 * 3, aligned.target256Rgb.size)
        assertEquals(golden.matrix.a, aligned.forwardM.a, 5e-3f)
        assertEquals(golden.matrix.b, aligned.forwardM.b, 5e-3f)
        assertEquals(golden.eyeDistance, aligned.eyeDistancePx, 1e-2f)
        assertTrue(aligned.insideImageFraction > 0.95f)
        assertEquals(5, aligned.mappedLandmarks.size)
        // Mapped landmarks should land close to the chosen template.
        val template = FaceGeometry.templates224[golden.pose]
        for (i in 0 until 5) {
            val p = aligned.mappedLandmarks[i]
            val dx = p.x - template[i].x
            val dy = p.y - template[i].y
            assertTrue(abs(dx) < 15f && abs(dy) < 15f)
        }
        // No wrong mirror: left eye is still to the left of right eye in crop.
        assertTrue(aligned.mappedLandmarks[0].x < aligned.mappedLandmarks[1].x)
    }

    @Test
    fun `degenerate landmarks return typed alignment failure`() {
        val engine = InsightFaceAlignmentEngine()
        val image = syntheticImage(200, 200)
        val allSame = List(5) { LocalPoint(50f, 50f) }
        val result = engine.align(
            image,
            DetectedFace(FaceBox(10f, 10f, 100f, 100f), 0.9f, allSame),
        )
        assertTrue(result is LocalProcessingResult.Failure)
        assertTrue((result as LocalProcessingResult.Failure).error is LocalProcessingError.AlignmentFailed)
    }

    @Test
    fun `inverse affine handles degenerate transform`() {
        val degenerate = AffineTransform(0f, 0f, 10f, 0f, 0f, 20f)
        assertNull(degenerate.invertOrNull())
    }

    @Test
    fun `mask has fade border, interior coverage and bounded alpha`() {
        val aligned = syntheticAligned()
        val mask = FaceMaskBuilder.buildLandmarkMask(aligned, BlendConfig())
        assertEquals(224 * 224, mask.size)
        assertTrue(mask.all { it.isFinite() && it in 0f..1f })
        assertEquals(0f, mask[0], 1e-6f)
        assertEquals(0f, mask[5 * 224 + 5], 1e-6f)
        assertEquals(0f, mask[223 * 224 + 223], 1e-6f)
        val center = 112 * 224 + 112
        assertTrue("Expected interior mask coverage", mask[center] > 0.5f)
        assertTrue(mask.max() > 0.9f)
        assertTrue(mask.count { it > 0.1f } > 1000)
        assertTrue(mask.count { it > 0.01f && it < 0.99f } > 100) // feathered edge
    }

    @Test
    fun `blend changes only masked ROI pixels and leaves outside mask bit-identical`() {
        val aligned = syntheticAligned()
        val generated = GeneratedFace256(ByteArray(256 * 256 * 3) { 240.toByte() })
        val output = ArgbImage(320, 320, IntArray(320 * 320) { i ->
            val x = i % 320; val y = i / 320
            (0xFF shl 24) or ((x * 255 / 320) shl 16) or ((y * 255 / 320) shl 8) or 80
        })
        val before = output.pixels.copyOf()
        val engine = LandmarkFaceBlendEngine()
        val result = engine.blend(output, aligned, generated, BlendConfig(luminanceCorrection = false))
        assertTrue(result is LocalProcessingResult.Success)
        val composite = (result as LocalProcessingResult.Success).value
        assertTrue(composite.changedPixels > 1000)
        assertNotNull(composite.changedBox)
        val mask = FaceMaskBuilder.buildLandmarkMask(aligned, BlendConfig())
        val forward = aligned.forwardM
        var changedOutside = 0
        var changedInside = 0
        for (y in 0 until 320) {
            for (x in 0 until 320) {
                val crop = forward.map(LocalPoint(x.toFloat(), y.toFloat()))
                val alpha = FaceGeometry.sampleMaskBilinear(mask, 224, 224, crop.x, crop.y)
                val changed = output.pixels[y * 320 + x] != before[y * 320 + x]
                if (changed) {
                    if (alpha <= 1e-6f) changedOutside++ else changedInside++
                }
            }
        }
        assertEquals("Pixels outside mask must not change", 0, changedOutside)
        assertTrue(changedInside > 0)
        val box = composite.changedBox!!
        assertTrue(box.x1 >= 0f && box.y1 >= 0f && box.x2 < 320f && box.y2 < 320f)
    }

    @Test
    fun `luminance correction changes only inside mask`() {
        val aligned = syntheticAligned()
        val generated = GeneratedFace256(ByteArray(256 * 256 * 3) { 245.toByte() })
        val basePixels = IntArray(320 * 320) { i ->
            val x = i % 320; val y = i / 320
            (0xFF shl 24) or ((60 + x / 8) shl 16) or ((40 + y / 8) shl 8) or 70
        }
        val outputNoColor = ArgbImage(320, 320, basePixels.copyOf())
        val outputColor = ArgbImage(320, 320, basePixels.copyOf())
        val engine = LandmarkFaceBlendEngine()
        assertTrue(engine.blend(outputNoColor, aligned, generated, BlendConfig(luminanceCorrection = false)) is LocalProcessingResult.Success)
        assertTrue(engine.blend(outputColor, aligned, generated, BlendConfig(luminanceCorrection = true)) is LocalProcessingResult.Success)
        val mask = FaceMaskBuilder.buildLandmarkMask(aligned, BlendConfig())
        var outsideDiff = 0
        for (y in 0 until 320) {
            for (x in 0 until 320) {
                val crop = aligned.forwardM.map(LocalPoint(x.toFloat(), y.toFloat()))
                val alpha = FaceGeometry.sampleMaskBilinear(mask, 224, 224, crop.x, crop.y)
                if (alpha <= 1e-6f && outputNoColor.pixels[y * 320 + x] != outputColor.pixels[y * 320 + x]) {
                    outsideDiff++
                }
            }
        }
        assertEquals(0, outsideDiff)
    }

    @Test
    fun `blend rejects degenerate geometry`() {
        val aligned = syntheticAligned().copy(mappedBox = FaceBox(10f, 10f, 10f, 10f))
        val output = ArgbImage(64, 64, IntArray(64 * 64) { 0xFF000000.toInt() })
        val result = LandmarkFaceBlendEngine().blend(output, aligned, GeneratedFace256(ByteArray(256 * 256 * 3)))
        assertTrue(result is LocalProcessingResult.Failure)
    }

    @Test
    fun `RgbLab roundtrips within small tolerance`() {
        val colors = listOf(
            Triple(0, 0, 0), Triple(255, 255, 255), Triple(128, 128, 128),
            Triple(200, 30, 40), Triple(20, 180, 90), Triple(12, 45, 230),
        )
        for ((r, g, b) in colors) {
            val lab = RgbLab.rgbToLab(r, g, b)
            val packed = RgbLab.labToRgb(lab)
            val rr = (packed shr 16) and 0xFF
            val gg = (packed shr 8) and 0xFF
            val bb = packed and 0xFF
            assertTrue(abs(rr - r) <= 2)
            assertTrue(abs(gg - g) <= 2)
            assertTrue(abs(bb - b) <= 2)
        }
    }

    private fun syntheticAligned(): AlignedFace {
        val crop = ByteArray(224 * 224 * 3) { i ->
            val channel = i % 3
            ((40 + (i / 3) % 100) + channel * 30).coerceAtMost(255).toByte()
        }
        val target = ByteArray(256 * 256 * 3) { 180.toByte() }
        val forward = AffineTransform(1f, 0f, -40f, 0f, 1f, -30f)
        val inverse = forward.invertOrNull()!!
        val landmarks = listOf(
            LocalPoint(70f, 80f), LocalPoint(130f, 80f), LocalPoint(100f, 110f),
            LocalPoint(75f, 140f), LocalPoint(125f, 140f),
        )
        return AlignedFace(
            crop224Rgb = crop,
            target256Rgb = target,
            forwardM = forward,
            inverseM = inverse,
            templateIndex = 2,
            mappedLandmarks = landmarks,
            mappedBox = FaceBox(40f, 40f, 160f, 170f),
            insideImageFraction = 1f,
            blackBorderFraction = 0f,
            eyeDistancePx = 60f,
            yawProxy = 0f,
            alignmentErrorSum = 5f,
        )
    }
}
