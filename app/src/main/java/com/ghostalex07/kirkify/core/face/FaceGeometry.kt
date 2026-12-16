package com.ghostalex07.kirkify.core.face

import com.ghostalex07.kirkify.domain.processing.ArgbImage
import com.ghostalex07.kirkify.domain.processing.LocalPoint
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.sqrt

/** Exact InsightFace 0.2.1 five-pose templates scaled to 224x224, and bilinear helpers. */
object FaceGeometry {
    private fun template(vararg points: Pair<Float, Float>): Array<LocalPoint> =
        points.map { LocalPoint(it.first * 2f, it.second * 2f) }.toTypedArray()

    val templates224: Array<Array<LocalPoint>> = arrayOf(
        template(
            51.642f to 50.115f,
            57.617f to 49.990f,
            35.740f to 69.007f,
            51.157f to 89.050f,
            57.025f to 89.702f,
        ),
        template(
            45.031f to 50.118f,
            65.568f to 50.872f,
            39.677f to 68.111f,
            45.177f to 86.190f,
            64.246f to 86.758f,
        ),
        template(
            39.730f to 51.138f,
            72.270f to 51.138f,
            56.000f to 68.493f,
            42.463f to 87.010f,
            69.537f to 87.010f,
        ),
        template(
            46.845f to 50.872f,
            67.382f to 50.118f,
            72.737f to 68.111f,
            48.167f to 86.758f,
            67.236f to 86.190f,
        ),
        template(
            54.796f to 49.990f,
            60.771f to 50.115f,
            76.673f to 69.007f,
            55.388f to 89.702f,
            61.257f to 89.050f,
        ),
    )

    data class SimilarityFit(
        val matrix: com.ghostalex07.kirkify.domain.processing.AffineTransform,
        val errorSum: Float,
        val templateIndex: Int,
    )

    fun fitSimilarity(landmarks: List<LocalPoint>, template: Array<LocalPoint>): SimilarityFit? {
        if (landmarks.size != 5 || template.size != 5) return null
        var mx = 0.0
        var my = 0.0
        var tx = 0.0
        var ty = 0.0
        for (i in 0 until 5) {
            mx += landmarks[i].x
            my += landmarks[i].y
            tx += template[i].x
            ty += template[i].y
        }
        mx /= 5.0; my /= 5.0; tx /= 5.0; ty /= 5.0
        var denom = 0.0
        var numU = 0.0
        var numV = 0.0
        for (i in 0 until 5) {
            val ax = landmarks[i].x - mx
            val ay = landmarks[i].y - my
            val bx = template[i].x - tx
            val by = template[i].y - ty
            denom += ax * ax + ay * ay
            numU += bx * ax + by * ay
            numV += by * ax - bx * ay
        }
        if (!denom.isFinite() || denom < 1e-12) return null
        val u = numU / denom
        val v = numV / denom
        val cx = tx - (u * mx - v * my)
        val cy = ty - (v * mx + u * my)
        if (!u.isFinite() || !v.isFinite() || !cx.isFinite() || !cy.isFinite()) return null
        val matrix = com.ghostalex07.kirkify.domain.processing.AffineTransform(
            a = u.toFloat(),
            b = (-v).toFloat(),
            c = cx.toFloat(),
            d = v.toFloat(),
            e = u.toFloat(),
            f = cy.toFloat(),
        )
        var error = 0.0
        for (i in 0 until 5) {
            val projected = matrix.map(landmarks[i])
            val dx = projected.x - template[i].x
            val dy = projected.y - template[i].y
            error += sqrt(dx.toDouble() * dx + dy.toDouble() * dy)
        }
        if (!error.isFinite()) return null
        return SimilarityFit(matrix, error.toFloat(), 0)
    }

    fun bestTemplate(landmarks: List<LocalPoint>): SimilarityFit? {
        var best: SimilarityFit? = null
        for (index in templates224.indices) {
            val fit = fitSimilarity(landmarks, templates224[index]) ?: continue
            val candidate = fit.copy(templateIndex = index)
            if (best == null || candidate.errorSum < best.errorSum) best = candidate
        }
        return best
    }

    fun clampByte(value: Float): Int {
        val rounded = kotlin.math.round(value).toInt()
        return rounded.coerceIn(0, 255)
    }

    private fun argbToRgb(pixel: Int): Int = pixel and 0x00FFFFFF

    /** Bilinear sample from ARGB image; returns packed 0xRRGGBB. borderZero returns 0 outside. */
    fun sampleArgbBilinear(
        image: ArgbImage,
        x: Float,
        y: Float,
        borderZero: Boolean,
    ): Int {
        val w = image.width
        val h = image.height
        if (borderZero && (x < 0f || y < 0f || x > (w - 1).toFloat() || y > (h - 1).toFloat())) {
            return 0
        }
        val cx = x.coerceIn(0f, (w - 1).toFloat())
        val cy = y.coerceIn(0f, (h - 1).toFloat())
        val x0 = floor(cx).toInt()
        val y0 = floor(cy).toInt()
        val x1 = (x0 + 1).coerceAtMost(w - 1)
        val y1 = (y0 + 1).coerceAtMost(h - 1)
        val wx = cx - x0
        val wy = cy - y0
        val p00 = argbToRgb(image.pixels[y0 * w + x0])
        val p10 = argbToRgb(image.pixels[y0 * w + x1])
        val p01 = argbToRgb(image.pixels[y1 * w + x0])
        val p11 = argbToRgb(image.pixels[y1 * w + x1])
        val r = channel(p00, 16) * (1 - wx) * (1 - wy) + channel(p10, 16) * wx * (1 - wy) +
            channel(p01, 16) * (1 - wx) * wy + channel(p11, 16) * wx * wy
        val g = channel(p00, 8) * (1 - wx) * (1 - wy) + channel(p10, 8) * wx * (1 - wy) +
            channel(p01, 8) * (1 - wx) * wy + channel(p11, 8) * wx * wy
        val b = channel(p00, 0) * (1 - wx) * (1 - wy) + channel(p10, 0) * wx * (1 - wy) +
            channel(p01, 0) * (1 - wx) * wy + channel(p11, 0) * wx * wy
        return (clampByte(r) shl 16) or (clampByte(g) shl 8) or clampByte(b)
    }

    private fun channel(packedRgb: Int, shift: Int): Float =
        ((packedRgb shr shift) and 0xFF).toFloat()

    /** Bilinear sample from packed RGB triplets (row-major); returns 0xRRGGBB. */
    fun sampleRgbBytesBilinear(
        bytes: ByteArray,
        width: Int,
        height: Int,
        x: Float,
        y: Float,
        borderZero: Boolean,
    ): Int {
        if (borderZero && (x < 0f || y < 0f || x > (width - 1).toFloat() || y > (height - 1).toFloat())) {
            return 0
        }
        val cx = x.coerceIn(0f, (width - 1).toFloat())
        val cy = y.coerceIn(0f, (height - 1).toFloat())
        val x0 = floor(cx).toInt()
        val y0 = floor(cy).toInt()
        val x1 = (x0 + 1).coerceAtMost(width - 1)
        val y1 = (y0 + 1).coerceAtMost(height - 1)
        val wx = cx - x0
        val wy = cy - y0
        val i00 = (y0 * width + x0) * 3
        val i10 = (y0 * width + x1) * 3
        val i01 = (y1 * width + x0) * 3
        val i11 = (y1 * width + x1) * 3
        val r = samples(bytes, i00, 0) * (1 - wx) * (1 - wy) + samples(bytes, i10, 0) * wx * (1 - wy) +
            samples(bytes, i01, 0) * (1 - wx) * wy + samples(bytes, i11, 0) * wx * wy
        val g = samples(bytes, i00, 1) * (1 - wx) * (1 - wy) + samples(bytes, i10, 1) * wx * (1 - wy) +
            samples(bytes, i01, 1) * (1 - wx) * wy + samples(bytes, i11, 1) * wx * wy
        val b = samples(bytes, i00, 2) * (1 - wx) * (1 - wy) + samples(bytes, i10, 2) * wx * (1 - wy) +
            samples(bytes, i01, 2) * (1 - wx) * wy + samples(bytes, i11, 2) * wx * wy
        return (clampByte(r) shl 16) or (clampByte(g) shl 8) or clampByte(b)
    }

    private fun samples(bytes: ByteArray, base: Int, offset: Int): Float =
        (bytes[base + offset].toInt() and 0xFF).toFloat()

    /** Bilinear sample from a float mask; borderZero returns 0 outside the crop. */
    fun sampleMaskBilinear(
        mask: FloatArray,
        width: Int,
        height: Int,
        x: Float,
        y: Float,
    ): Float {
        if (x < 0f || y < 0f || x > (width - 1).toFloat() || y > (height - 1).toFloat()) return 0f
        val x0 = floor(x).toInt()
        val y0 = floor(y).toInt()
        val x1 = (x0 + 1).coerceAtMost(width - 1)
        val y1 = (y0 + 1).coerceAtMost(height - 1)
        val wx = x - x0
        val wy = y - y0
        val v00 = mask[y0 * width + x0]
        val v10 = mask[y0 * width + x1]
        val v01 = mask[y1 * width + x0]
        val v11 = mask[y1 * width + x1]
        return v00 * (1 - wx) * (1 - wy) + v10 * wx * (1 - wy) +
            v01 * (1 - wx) * wy + v11 * wx * wy
    }

    /** Bilinear resize of RGB bytes using OpenCV-style half-pixel coordinates. */
    fun resizeRgbBilinear(
        src: ByteArray,
        srcW: Int,
        srcH: Int,
        dstW: Int,
        dstH: Int,
    ): ByteArray {
        val out = ByteArray(dstW * dstH * 3)
        val scaleX = srcW.toFloat() / dstW.toFloat()
        val scaleY = srcH.toFloat() / dstH.toFloat()
        for (dy in 0 until dstH) {
            val sy = ((dy + 0.5f) * scaleY - 0.5f).coerceIn(0f, (srcH - 1).toFloat())
            val y0 = floor(sy).toInt()
            val y1 = (y0 + 1).coerceAtMost(srcH - 1)
            val wy = sy - y0
            for (dx in 0 until dstW) {
                val sx = ((dx + 0.5f) * scaleX - 0.5f).coerceIn(0f, (srcW - 1).toFloat())
                val x0 = floor(sx).toInt()
                val x1 = (x0 + 1).coerceAtMost(srcW - 1)
                val wx = sx - x0
                val i00 = (y0 * srcW + x0) * 3
                val i10 = (y0 * srcW + x1) * 3
                val i01 = (y1 * srcW + x0) * 3
                val i11 = (y1 * srcW + x1) * 3
                val outI = (dy * dstW + dx) * 3
                for (c in 0 until 3) {
                    val value = (src[i00 + c].toInt() and 0xFF) * (1 - wx) * (1 - wy) +
                        (src[i10 + c].toInt() and 0xFF) * wx * (1 - wy) +
                        (src[i01 + c].toInt() and 0xFF) * (1 - wx) * wy +
                        (src[i11 + c].toInt() and 0xFF) * wx * wy
                    out[outI + c] = clampByte(value).toByte()
                }
            }
        }
        return out
    }

    /** Bilinear resize of RGB bytes to a smaller/other size with explicit bounds. */
    fun rgbToPacked(bytes: ByteArray, offset: Int): Int {
        val r = bytes[offset].toInt() and 0xFF
        val g = bytes[offset + 1].toInt() and 0xFF
        val b = bytes[offset + 2].toInt() and 0xFF
        return (r shl 16) or (g shl 8) or b
    }
}
