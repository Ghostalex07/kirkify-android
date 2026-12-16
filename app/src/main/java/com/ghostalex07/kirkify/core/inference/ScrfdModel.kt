package com.ghostalex07.kirkify.core.inference

import com.ghostalex07.kirkify.core.face.FaceGeometry
import com.ghostalex07.kirkify.domain.processing.ArgbImage
import com.ghostalex07.kirkify.domain.processing.DetectedFace
import com.ghostalex07.kirkify.domain.processing.FaceBox
import com.ghostalex07.kirkify.domain.processing.LocalPoint
import com.ghostalex07.kirkify.domain.processing.LocalProcessingError
import com.ghostalex07.kirkify.domain.processing.LocalProcessingResult
import kotlin.math.max
import kotlin.math.min

object ScrfdContract {
    const val INPUT_NAME = "input.1"
    val SCORE_NAMES = arrayOf("448", "471", "494")
    val BBOX_NAMES = arrayOf("451", "474", "497")
    val KPS_NAMES = arrayOf("454", "477", "500")
    val OUTPUT_NAMES: Set<String> = (SCORE_NAMES + BBOX_NAMES + KPS_NAMES).toSet()
    val STRIDES = intArrayOf(8, 16, 32)
}

data class ScrfdPreprocessedInput(
    val input: FloatArray,
    val inputSize: Int,
    val newWidth: Int,
    val newHeight: Int,
    val detScale: Float,
)

/** Exact SCRFD 0.2.1 preprocessing: aspect-fit top-left pad, RGB, (px-127.5)/128. */
object ScrfdPreprocessor {
    fun preprocess(image: ArgbImage, inputSize: Int = 640): ScrfdPreprocessedInput {
        require(inputSize > 0 && inputSize % 32 == 0) { "inputSize must be a positive multiple of 32" }
        val w0 = image.width
        val h0 = image.height
        val imRatio = h0.toFloat() / w0.toFloat()
        val newW: Int
        val newH: Int
        if (imRatio > 1f) {
            newH = inputSize
            newW = (newH / imRatio).toInt()
        } else {
            newW = inputSize
            newH = (newW * imRatio).toInt()
        }
        val safeW = max(1, newW)
        val safeH = max(1, newH)
        val detScale = safeH.toFloat() / h0.toFloat()
        val input = FloatArray(3 * inputSize * inputSize)
        val zeroVal = (0f - 127.5f) / 128f
        input.fill(zeroVal)
        val plane = inputSize * inputSize
        val scaleX = w0.toFloat() / safeW.toFloat()
        val scaleY = h0.toFloat() / safeH.toFloat()
        for (y in 0 until safeH) {
            val sy = ((y + 0.5f) * scaleY - 0.5f).coerceIn(0f, (h0 - 1).toFloat())
            for (x in 0 until safeW) {
                val sx = ((x + 0.5f) * scaleX - 0.5f).coerceIn(0f, (w0 - 1).toFloat())
                val rgb = FaceGeometry.sampleArgbBilinear(image, sx, sy, borderZero = false)
                val dst = y * inputSize + x
                input[dst] = (((rgb shr 16) and 0xFF) - 127.5f) / 128f
                input[plane + dst] = (((rgb shr 8) and 0xFF) - 127.5f) / 128f
                input[2 * plane + dst] = ((rgb and 0xFF) - 127.5f) / 128f
            }
        }
        return ScrfdPreprocessedInput(input, inputSize, safeW, safeH, detScale)
    }
}

class ScrfdRawOutput(
    val inputSize: Int,
    val score8: FloatArray,
    val score16: FloatArray,
    val score32: FloatArray,
    val bbox8: FloatArray,
    val bbox16: FloatArray,
    val bbox32: FloatArray,
    val kps8: FloatArray,
    val kps16: FloatArray,
    val kps32: FloatArray,
)

object ScrfdDecoder {
    fun decode(
        output: ScrfdRawOutput,
        detScale: Float,
        threshold: Float = 0.6f,
        nmsThreshold: Float = 0.4f,
        maxFaces: Int = 10,
    ): LocalProcessingResult<List<DetectedFace>> {
        if (!detScale.isFinite() || detScale <= 0f) {
            return LocalProcessingResult.Failure(
                LocalProcessingError.DetectorFailed("Invalid detector scale"),
            )
        }
        val inputSize = output.inputSize
        if (inputSize <= 0 || inputSize % 32 != 0) {
            return LocalProcessingResult.Failure(
                LocalProcessingError.DetectorFailed("Invalid detector input size"),
            )
        }
        val scores = arrayOf(output.score8, output.score16, output.score32)
        val boxes = arrayOf(output.bbox8, output.bbox16, output.bbox32)
        val kpss = arrayOf(output.kps8, output.kps16, output.kps32)
        val candidates = ArrayList<DetectedFace>()
        for (s in 0 until 3) {
            val stride = ScrfdContract.STRIDES[s]
            val fw = inputSize / stride
            val expectedAnchors = fw * fw * 2
            val score = scores[s]
            val bbox = boxes[s]
            val kps = kpss[s]
            if (score.size != expectedAnchors || bbox.size != expectedAnchors * 4 ||
                kps.size != expectedAnchors * 10
            ) {
                return LocalProcessingResult.Failure(
                    LocalProcessingError.DetectorFailed(
                        "Unexpected SCRFD output shape at stride $stride " +
                            "(scores=${score.size}, bbox=${bbox.size}, kps=${kps.size}, expected=$expectedAnchors)",
                    ),
                )
            }
            for (i in 0 until expectedAnchors) {
                val sc = score[i]
                if (!(sc >= threshold)) continue
                val loc = i / 2
                val c = loc % fw
                val r = loc / fw
                val cx = (c * stride).toFloat()
                val cy = (r * stride).toFloat()
                val x1 = (cx - bbox[i * 4] * stride) / detScale
                val y1 = (cy - bbox[i * 4 + 1] * stride) / detScale
                val x2 = (cx + bbox[i * 4 + 2] * stride) / detScale
                val y2 = (cy + bbox[i * 4 + 3] * stride) / detScale
                if (!x1.isFinite() || !y1.isFinite() || !x2.isFinite() || !y2.isFinite()) continue
                val landmarks = ArrayList<LocalPoint>(5)
                var valid = true
                for (k in 0 until 5) {
                    val px = (cx + kps[i * 10 + 2 * k] * stride) / detScale
                    val py = (cy + kps[i * 10 + 2 * k + 1] * stride) / detScale
                    if (!px.isFinite() || !py.isFinite()) {
                        valid = false
                        break
                    }
                    landmarks += LocalPoint(px, py)
                }
                if (!valid) continue
                candidates += DetectedFace(
                    box = FaceBox(x1, y1, x2, y2),
                    score = sc,
                    landmarks = landmarks,
                )
            }
        }
        if (candidates.isEmpty()) return LocalProcessingResult.Success(emptyList())
        val sorted = candidates.sortedWith(
            compareByDescending<DetectedFace> { it.score }
                .thenBy { it.box.y1 }
                .thenBy { it.box.x1 },
        )
        val kept = ArrayList<DetectedFace>()
        var remaining: List<DetectedFace> = sorted
        while (remaining.isNotEmpty()) {
            val best = remaining[0]
            kept += best
            val next = ArrayList<DetectedFace>()
            val areaBest = max(0f, best.box.x2 - best.box.x1 + 1f) *
                max(0f, best.box.y2 - best.box.y1 + 1f)
            for (i in 1 until remaining.size) {
                val other = remaining[i]
                val areaOther = max(0f, other.box.x2 - other.box.x1 + 1f) *
                    max(0f, other.box.y2 - other.box.y1 + 1f)
                val xx1 = max(best.box.x1, other.box.x1)
                val yy1 = max(best.box.y1, other.box.y1)
                val xx2 = min(best.box.x2, other.box.x2)
                val yy2 = min(best.box.y2, other.box.y2)
                val w = max(0f, xx2 - xx1 + 1f)
                val h = max(0f, yy2 - yy1 + 1f)
                val inter = w * h
                val ovr = inter / (areaBest + areaOther - inter + 1e-9f)
                if (ovr <= nmsThreshold) next += other
            }
            remaining = next
        }
        val ordered = kept.sortedWith(
            compareByDescending<DetectedFace> { it.score }
                .thenBy { it.box.y1 }
                .thenBy { it.box.x1 },
        ).take(maxFaces.coerceAtLeast(0)).mapIndexed { index, face -> face.copy(order = index) }
        return LocalProcessingResult.Success(ordered)
    }
}
