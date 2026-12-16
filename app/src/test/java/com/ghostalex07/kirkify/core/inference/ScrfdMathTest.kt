package com.ghostalex07.kirkify.core.inference

import com.ghostalex07.kirkify.domain.processing.ArgbImage
import com.ghostalex07.kirkify.domain.processing.LocalProcessingError
import com.ghostalex07.kirkify.domain.processing.LocalProcessingResult
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScrfdMathTest {
    private fun emptyRaw(inputSize: Int): ScrfdRawOutput {
        fun anchors(stride: Int) = (inputSize / stride) * (inputSize / stride) * 2
        val a8 = anchors(8); val a16 = anchors(16); val a32 = anchors(32)
        return ScrfdRawOutput(
            inputSize = inputSize,
            score8 = FloatArray(a8), score16 = FloatArray(a16), score32 = FloatArray(a32),
            bbox8 = FloatArray(a8 * 4), bbox16 = FloatArray(a16 * 4), bbox32 = FloatArray(a32 * 4),
            kps8 = FloatArray(a8 * 10), kps16 = FloatArray(a16 * 10), kps32 = FloatArray(a32 * 10),
        )
    }

    @Test
    fun `decodes anchor box and five landmarks with detScale`() {
        val raw = emptyRaw(640)
        val fw = 640 / 8
        val loc = 10 * fw + 20
        val variant = 1
        val i = loc * 2 + variant
        raw.score8[i] = 0.9f
        val b = i * 4
        raw.bbox8[b] = 0.5f
        raw.bbox8[b + 1] = 0.25f
        raw.bbox8[b + 2] = 1.0f
        raw.bbox8[b + 3] = 1.5f
        for (k in 0 until 5) {
            raw.kps8[i * 10 + 2 * k] = 0.1f * (k + 1)
            raw.kps8[i * 10 + 2 * k + 1] = 0.2f * (k + 1)
        }
        val result = ScrfdDecoder.decode(raw, detScale = 0.5f)
        assertTrue(result is LocalProcessingResult.Success)
        val faces = (result as LocalProcessingResult.Success).value
        assertEquals(1, faces.size)
        val face = faces[0]
        assertEquals(0, face.order)
        assertEquals(312f, face.box.x1, 1e-4f)
        assertEquals(156f, face.box.y1, 1e-4f)
        assertEquals(336f, face.box.x2, 1e-4f)
        assertEquals(184f, face.box.y2, 1e-4f)
        for (k in 0 until 5) {
            val expectedX = (160f + 0.1f * (k + 1) * 8f) / 0.5f
            val expectedY = (80f + 0.2f * (k + 1) * 8f) / 0.5f
            assertEquals(expectedX, face.landmarks[k].x, 1e-4f)
            assertEquals(expectedY, face.landmarks[k].y, 1e-4f)
        }
    }

    @Test
    fun `thresholds scores nms sorts deterministically and caps faces`() {
        val raw = emptyRaw(640)
        val fw = 640 / 8
        fun putFace(r: Int, c: Int, score: Float, dx: Float, variant: Int = 0) {
            val i = (r * fw + c) * 2 + variant
            raw.score8[i] = score
            val b = i * 4
            raw.bbox8[b] = dx
            raw.bbox8[b + 1] = dx
            raw.bbox8[b + 2] = dx
            raw.bbox8[b + 3] = dx
        }
        putFace(10, 10, 0.95f, 1f)
        putFace(12, 12, 0.50f, 1f) // below threshold
        putFace(10, 10, 0.80f, 1.1f, variant = 1) // overlapping 0.95 -> NMS
        putFace(20, 20, 0.90f, 1f) // non-overlap
        putFace(20, 20, 0.75f, 1f, variant = 1) // overlapping same location
        val result = ScrfdDecoder.decode(raw, detScale = 1f)
        val faces = (result as LocalProcessingResult.Success).value
        // 0.95 and 0.90 kept; 0.80/0.75 overlapped/removed; 0.50 filtered.
        assertEquals(listOf(0.95f, 0.90f), faces.map { it.score })
        assertEquals(listOf(0, 1), faces.map { it.order })

        val many = emptyRaw(640)
        val stride8 = 640 / 8
        for (n in 0 until 12) {
            val i = (n * stride8 + n) * 2
            many.score8[i] = 0.7f + n * 0.01f
            val b = i * 4
            many.bbox8[b] = 0.2f; many.bbox8[b + 1] = 0.2f
            many.bbox8[b + 2] = 0.2f; many.bbox8[b + 3] = 0.2f
        }
        val capped = (ScrfdDecoder.decode(many, detScale = 1f, maxFaces = 10) as LocalProcessingResult.Success).value
        assertEquals(10, capped.size)
        assertEquals(0, capped.first().order)
        assertEquals(0.81f, capped.first().score, 1e-5f)
        assertEquals(0.72f, capped.last().score, 1e-5f)
    }

    @Test
    fun `empty candidates return empty list`() {
        val raw = emptyRaw(640)
        val result = ScrfdDecoder.decode(raw, detScale = 1f)
        assertTrue(result is LocalProcessingResult.Success)
        assertTrue((result as LocalProcessingResult.Success).value.isEmpty())
    }

    @Test
    fun `wrong raw shape returns typed detector failure`() {
        val base = emptyRaw(640)
        val bad = ScrfdRawOutput(
            inputSize = 640,
            score8 = base.score8,
            score16 = FloatArray(3),
            score32 = base.score32,
            bbox8 = base.bbox8,
            bbox16 = base.bbox16,
            bbox32 = base.bbox32,
            kps8 = base.kps8,
            kps16 = base.kps16,
            kps32 = base.kps32,
        )
        val result = ScrfdDecoder.decode(bad, detScale = 1f)
        assertTrue(result is LocalProcessingResult.Failure)
        val error = (result as LocalProcessingResult.Failure).error
        assertTrue(error is LocalProcessingError.DetectorFailed)
        assertTrue((error as LocalProcessingError.DetectorFailed).reason.contains("stride 16"))
    }

    @Test
    fun `preprocessor matches aspect fit top-left padding and channel normalization`() {
        val landscape = ArgbImage(1000, 500, IntArray(1000 * 500) { 0xFF8040FF.toInt() })
        val pp = ScrfdPreprocessor.preprocess(landscape, 640)
        assertEquals(640, pp.newWidth)
        assertEquals(320, pp.newHeight)
        assertEquals(0.64f, pp.detScale, 1e-6f)
        assertEquals(3 * 640 * 640, pp.input.size)
        val plane = 640 * 640
        assertEquals((128f - 127.5f) / 128f, pp.input[0], 1e-6f)
        assertEquals((64f - 127.5f) / 128f, pp.input[plane], 1e-6f)
        assertEquals((255f - 127.5f) / 128f, pp.input[2 * plane], 1e-6f)
        // padded row y=320 should be zeroVal
        val zeroVal = (0f - 127.5f) / 128f
        assertEquals(zeroVal, pp.input[320 * 640], 1e-6f)
        assertEquals(zeroVal, pp.input[plane + 320 * 640], 1e-6f)
        assertEquals(zeroVal, pp.input[2 * plane + 320 * 640], 1e-6f)

        val portrait = ArgbImage(500, 1000, IntArray(500 * 1000) { 0xFF101010.toInt() })
        val ppPortrait = ScrfdPreprocessor.preprocess(portrait, 640)
        assertEquals(320, ppPortrait.newWidth)
        assertEquals(640, ppPortrait.newHeight)
        assertEquals(0.64f, ppPortrait.detScale, 1e-6f)
        // padded column x=320 should be zeroVal
        assertEquals(zeroVal, ppPortrait.input[320], 1e-6f)
        assertEquals(zeroVal, ppPortrait.input[plane + 320], 1e-6f)
        assertTrue(ppPortrait.input.all { it.isFinite() })
    }
}
