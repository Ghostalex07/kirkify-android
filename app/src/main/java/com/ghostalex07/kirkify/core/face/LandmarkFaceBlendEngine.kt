package com.ghostalex07.kirkify.core.face

import com.ghostalex07.kirkify.domain.processing.AlignedFace
import com.ghostalex07.kirkify.domain.processing.ArgbImage
import com.ghostalex07.kirkify.domain.processing.BlendConfig
import com.ghostalex07.kirkify.domain.processing.CompositeResult
import com.ghostalex07.kirkify.domain.processing.FaceBlendEngine
import com.ghostalex07.kirkify.domain.processing.FaceBox
import com.ghostalex07.kirkify.domain.processing.GeneratedFace256
import com.ghostalex07.kirkify.domain.processing.LocalPoint
import com.ghostalex07.kirkify.domain.processing.LocalProcessingError
import com.ghostalex07.kirkify.domain.processing.LocalProcessingResult
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Pure Kotlin blending: landmark mask + Gaussian feather + optional LAB
 * luminance correction + ROI inverse warp + alpha composite. Pixel changes are
 * confined to the face ROI/mask; no full-size float buffers are allocated.
 */
class LandmarkFaceBlendEngine : FaceBlendEngine {
    override fun blend(
        output: ArgbImage,
        aligned: AlignedFace,
        generated: GeneratedFace256,
        config: BlendConfig,
    ): LocalProcessingResult<CompositeResult> {
        if (!aligned.mappedBox.width.isFinite() || aligned.mappedBox.width <= 0f ||
            !aligned.mappedBox.height.isFinite() || aligned.mappedBox.height <= 0f
        ) {
            return LocalProcessingResult.Failure(
                LocalProcessingError.InvalidInput("Degenerate face mask geometry"),
            )
        }
        val mask = FaceMaskBuilder.buildLandmarkMask(aligned, config)
        val resized = FaceGeometry.resizeRgbBilinear(generated.rgb, 256, 256, 224, 224)
        if (config.luminanceCorrection) {
            applyLuminanceCorrection(resized, aligned.crop224Rgb, mask)
        }
        val inv = aligned.inverseM
        val forward = aligned.forwardM
        if (!inv.a.isFinite() || !inv.b.isFinite() || !inv.c.isFinite() ||
            !inv.d.isFinite() || !inv.e.isFinite() || !inv.f.isFinite() ||
            !forward.a.isFinite() || !forward.d.isFinite()
        ) {
            return LocalProcessingResult.Failure(
                LocalProcessingError.InvalidInput("Non-finite inverse transform"),
            )
        }
        val cropCorners = listOf(
            LocalPoint(0f, 0f),
            LocalPoint(223f, 0f),
            LocalPoint(223f, 223f),
            LocalPoint(0f, 223f),
        ).map(inv::map)
        val minX = floor(cropCorners.minOf { it.x }).toInt().coerceAtLeast(0)
        val maxX = ceil(cropCorners.maxOf { it.x }).toInt().coerceAtMost(output.width - 1)
        val minY = floor(cropCorners.minOf { it.y }).toInt().coerceAtLeast(0)
        val maxY = ceil(cropCorners.maxOf { it.y }).toInt().coerceAtMost(output.height - 1)
        if (maxX < minX || maxY < minY) {
            return LocalProcessingResult.Success(CompositeResult(0, null, 0f))
        }

        var changed = 0
        var changedMinX = Int.MAX_VALUE
        var changedMinY = Int.MAX_VALUE
        var changedMaxX = Int.MIN_VALUE
        var changedMaxY = Int.MIN_VALUE
        for (y in minY..maxY) {
            val row = y * output.width
            for (x in minX..maxX) {
                val crop = forward.map(LocalPoint(x.toFloat(), y.toFloat()))
                val alpha = FaceGeometry.sampleMaskBilinear(mask, 224, 224, crop.x, crop.y)
                if (alpha <= 1e-6f) continue
                val rgb = FaceGeometry.sampleRgbBytesBilinear(
                    resized, 224, 224, crop.x, crop.y, borderZero = false,
                )
                val a = alpha.coerceIn(0f, 1f)
                val idx = row + x
                val target = output.pixels[idx]
                val tr = (target shr 16) and 0xFF
                val tg = (target shr 8) and 0xFF
                val tb = target and 0xFF
                val fr = (rgb shr 16) and 0xFF
                val fg = (rgb shr 8) and 0xFF
                val fb = rgb and 0xFF
                val nr = FaceGeometry.clampByte(tr * (1f - a) + fr * a)
                val ng = FaceGeometry.clampByte(tg * (1f - a) + fg * a)
                val nb = FaceGeometry.clampByte(tb * (1f - a) + fb * a)
                val newPixel = (0xFF shl 24) or (nr shl 16) or (ng shl 8) or nb
                if (newPixel != target) {
                    output.pixels[idx] = newPixel
                    changed++
                    if (x < changedMinX) changedMinX = x
                    if (x > changedMaxX) changedMaxX = x
                    if (y < changedMinY) changedMinY = y
                    if (y > changedMaxY) changedMaxY = y
                }
            }
        }
        val box = if (changed > 0) {
            FaceBox(changedMinX.toFloat(), changedMinY.toFloat(), changedMaxX.toFloat(), changedMaxY.toFloat())
        } else {
            null
        }
        var maskPixels = 0
        for (v in mask) if (v > 0.5f) maskPixels++
        return LocalProcessingResult.Success(
            CompositeResult(
                changedPixels = changed,
                changedBox = box,
                maskCoverage = maskPixels.toFloat() / (224f * 224f),
            ),
        )
    }

    private fun applyLuminanceCorrection(
        swapped: ByteArray,
        target: ByteArray,
        mask: FloatArray,
    ) {
        val selected = ArrayList<Int>(2048)
        for (i in mask.indices) {
            if (mask[i] > 0.5f) selected.add(i)
        }
        if (selected.size < 20) return
        val count = selected.size
        val lS = FloatArray(count)
        val lT = FloatArray(count)
        val aS = FloatArray(count)
        val bS = FloatArray(count)
        var sumLs = 0.0; var sumLt = 0.0
        for (k in 0 until count) {
            val i = selected[k] * 3
            val labS = RgbLab.rgbToLab(
                swapped[i].toInt() and 0xFF,
                swapped[i + 1].toInt() and 0xFF,
                swapped[i + 2].toInt() and 0xFF,
            )
            val labT = RgbLab.rgbToLab(
                target[i].toInt() and 0xFF,
                target[i + 1].toInt() and 0xFF,
                target[i + 2].toInt() and 0xFF,
            )
            lS[k] = labS.l; aS[k] = labS.a; bS[k] = labS.b; lT[k] = labT.l
            sumLs += labS.l; sumLt += labT.l
        }
        val meanLs = (sumLs / count).toFloat()
        val meanLt = (sumLt / count).toFloat()
        var varLs = 0.0
        var varLt = 0.0
        for (k in 0 until count) {
            val ds = lS[k] - meanLs
            val dt = lT[k] - meanLt
            varLs += ds * ds
            varLt += dt * dt
        }
        var stdS = sqrt((varLs / count)).toFloat()
        val stdT = sqrt((varLt / count)).toFloat()
        if (stdS < 1e-3f) stdS = 1f
        for (k in 0 until count) {
            val i = selected[k] * 3
            val newL = ((lS[k] - meanLs) * (stdT / stdS) + meanLt).coerceIn(0f, 255f)
            val rgb = RgbLab.labToRgb(RgbLab.Lab(newL, aS[k], bS[k]))
            swapped[i] = ((rgb shr 16) and 0xFF).toByte()
            swapped[i + 1] = ((rgb shr 8) and 0xFF).toByte()
            swapped[i + 2] = (rgb and 0xFF).toByte()
        }
    }
}
