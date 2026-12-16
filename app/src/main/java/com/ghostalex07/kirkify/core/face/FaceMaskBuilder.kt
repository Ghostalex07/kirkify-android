package com.ghostalex07.kirkify.core.face

import com.ghostalex07.kirkify.domain.processing.AlignedFace
import com.ghostalex07.kirkify.domain.processing.BlendConfig
import com.ghostalex07.kirkify.domain.processing.LocalPoint
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.floor

/**
 * Landmark face mask + erode + border fade + Gaussian feather.
 * Mirrors Phase 5.2.2B pipeline.py make_mask_landmark (A method).
 */
object FaceMaskBuilder {
    const val CROP_SIZE = 224

    fun buildLandmarkMask(aligned: AlignedFace, config: BlendConfig = BlendConfig()): FloatArray {
        val box = aligned.mappedBox
        val bx1 = box.x1
        val by1 = box.y1
        val bx2 = box.x2
        val by2 = box.y2
        val bw = bx2 - bx1
        val bh = by2 - by1
        val polygon = mutableListOf<LocalPoint>()
        polygon += LocalPoint(bx1 + 0.20f * bw, by1 + 0.04f * bh)
        polygon += LocalPoint(bx1 + 0.80f * bw, by1 + 0.04f * bh)
        polygon += LocalPoint(bx1 + 0.98f * bw, by1 + 0.38f * bh)
        polygon += LocalPoint(bx1 + 0.90f * bw, by1 + 0.72f * bh)
        polygon += LocalPoint(bx1 + 0.68f * bw, by2 - 0.03f * bh)
        polygon += LocalPoint(bx1 + 0.50f * bw, by2 + 0.01f * bh)
        polygon += LocalPoint(bx1 + 0.32f * bw, by2 - 0.03f * bh)
        polygon += LocalPoint(bx1 + 0.10f * bw, by1 + 0.72f * bh)
        polygon += LocalPoint(bx1 + 0.02f * bw, by1 + 0.38f * bh)
        polygon += aligned.mappedLandmarks
        val hull = convexHull(polygon.map { LocalPoint(it.x.toInt().toFloat(), it.y.toInt().toFloat()) })
        val binary = ByteArray(CROP_SIZE * CROP_SIZE)
        if (hull.size >= 3) {
            var minY = CROP_SIZE
            var maxY = -1
            for (p in hull) {
                minY = minOf(minY, p.y.toInt())
                maxY = maxOf(maxY, p.y.toInt())
            }
            minY = minY.coerceAtLeast(0)
            maxY = maxY.coerceAtMost(CROP_SIZE - 1)
            for (y in minY..maxY) {
                val py = y + 0.5f
                for (x in 0 until CROP_SIZE) {
                    val px = x + 0.5f
                    if (pointInPolygon(px, py, hull)) {
                        binary[y * CROP_SIZE + x] = 1
                    }
                }
            }
        }
        val eroded = if (config.erodePx > 0) {
            erode(binary, CROP_SIZE, CROP_SIZE, config.erodePx)
        } else {
            binary
        }
        val fade = if (config.borderFadePx > 0) config.borderFadePx else (2f * config.sigma).toInt()
        if (fade > 0) {
            val clip = fade.coerceAtMost(CROP_SIZE / 2)
            for (y in 0 until CROP_SIZE) {
                for (x in 0 until CROP_SIZE) {
                    if (x < clip || y < clip || x >= CROP_SIZE - clip || y >= CROP_SIZE - clip) {
                        eroded[y * CROP_SIZE + x] = 0
                    }
                }
            }
        }
        val blurred = if (config.sigma > 0f) {
            gaussianBlur(eroded, CROP_SIZE, CROP_SIZE, config.sigma)
        } else {
            FloatArray(eroded.size) { if (eroded[it] != 0.toByte()) 1f else 0f }
        }
        for (i in blurred.indices) blurred[i] = blurred[i].coerceIn(0f, 1f)
        return blurred
    }

    private fun convexHull(points: List<LocalPoint>): List<LocalPoint> {
        val sorted = points.sortedWith(compareBy<LocalPoint> { it.x }.thenBy { it.y })
        if (sorted.size <= 2) return sorted
        fun cross(o: LocalPoint, a: LocalPoint, b: LocalPoint): Float =
            (a.x - o.x) * (b.y - o.y) - (a.y - o.y) * (b.x - o.x)
        val lower = ArrayList<LocalPoint>()
        for (p in sorted) {
            while (lower.size >= 2 && cross(lower[lower.size - 2], lower[lower.size - 1], p) <= 0f) {
                lower.removeAt(lower.size - 1)
            }
            lower += p
        }
        val upper = ArrayList<LocalPoint>()
        for (i in sorted.indices.reversed()) {
            val p = sorted[i]
            while (upper.size >= 2 && cross(upper[upper.size - 2], upper[upper.size - 1], p) <= 0f) {
                upper.removeAt(upper.size - 1)
            }
            upper += p
        }
        lower.removeAt(lower.size - 1)
        upper.removeAt(upper.size - 1)
        return lower + upper
    }

    private fun pointInPolygon(x: Float, y: Float, poly: List<LocalPoint>): Boolean {
        var inside = false
        var j = poly.size - 1
        for (i in poly.indices) {
            val xi = poly[i].x
            val yi = poly[i].y
            val xj = poly[j].x
            val yj = poly[j].y
            val intersect = ((yi > y) != (yj > y)) &&
                (x < (xj - xi) * (y - yi) / (yj - yi + 1e-12f) + xi)
            if (intersect) inside = !inside
            j = i
        }
        return inside
    }

    private fun erode(input: ByteArray, width: Int, height: Int, kernel: Int): ByteArray {
        val out = ByteArray(input.size)
        val radius = kernel / 2
        for (y in 0 until height) {
            for (x in 0 until width) {
                if (input[y * width + x] == 0.toByte()) continue
                var all = true
                for (dy in -radius..radius) {
                    val ny = y + dy
                    if (ny !in 0 until height) {
                        all = false
                        break
                    }
                    for (dx in -radius..radius) {
                        val nx = x + dx
                        if (nx !in 0 until width || input[ny * width + nx] == 0.toByte()) {
                            all = false
                            break
                        }
                    }
                    if (!all) break
                }
                if (all) out[y * width + x] = 1
            }
        }
        return out
    }

    private fun gaussianBlur(input: ByteArray, width: Int, height: Int, sigma: Float): FloatArray {
        val radius = ceil(3.0 * sigma).toInt().coerceAtLeast(1)
        val kernel = FloatArray(radius * 2 + 1)
        var sum = 0f
        for (i in -radius..radius) {
            val v = exp(-(i * i) / (2.0 * sigma * sigma)).toFloat()
            kernel[i + radius] = v
            sum += v
        }
        for (i in kernel.indices) kernel[i] /= sum
        val tmp = FloatArray(input.size)
        val out = FloatArray(input.size)
        for (y in 0 until height) {
            for (x in 0 until width) {
                var acc = 0f
                for (k in -radius..radius) {
                    val nx = x + k
                    if (nx in 0 until width) {
                        acc += (if (input[y * width + nx] != 0.toByte()) 1f else 0f) * kernel[k + radius]
                    }
                }
                tmp[y * width + x] = acc
            }
        }
        for (y in 0 until height) {
            for (x in 0 until width) {
                var acc = 0f
                for (k in -radius..radius) {
                    val ny = y + k
                    if (ny in 0 until height) {
                        acc += tmp[ny * width + x] * kernel[k + radius]
                    }
                }
                out[y * width + x] = acc
            }
        }
        return out
    }
}
